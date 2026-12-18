package uk.gov.justice.laa.portal.landingpage.controller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.modelmapper.ModelMapper;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.ClientAuthorizationRequiredException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.view.RedirectView;

import lombok.extern.slf4j.Slf4j;
import uk.gov.justice.laa.datauserapi.contracts.dto.AppRoleView;
import uk.gov.justice.laa.datauserapi.contracts.dto.OfficeView;
import uk.gov.justice.laa.datauserapi.contracts.response.UserAccountSummaryView;
import uk.gov.justice.laa.datauserapi.contracts.response.UserProfileDetailView;
import uk.gov.justice.laa.datauserapi.contracts.response.UserView;
import uk.gov.justice.laa.portal.landingpage.client.UserDataApiClientException;
import uk.gov.justice.laa.portal.landingpage.config.DataApiFeatureFlagService;
import uk.gov.justice.laa.portal.landingpage.constants.ModelAttributes;
import uk.gov.justice.laa.portal.landingpage.dto.AppDto;
import uk.gov.justice.laa.portal.landingpage.dto.AppRoleDto;
import uk.gov.justice.laa.portal.landingpage.dto.EntraUserDto;
import uk.gov.justice.laa.portal.landingpage.dto.FirmDto;
import uk.gov.justice.laa.portal.landingpage.dto.OfficeDto;
import uk.gov.justice.laa.portal.landingpage.entity.App;
import uk.gov.justice.laa.portal.landingpage.entity.EntraUser;
import uk.gov.justice.laa.portal.landingpage.entity.Firm;
import uk.gov.justice.laa.portal.landingpage.entity.Office;
import uk.gov.justice.laa.portal.landingpage.entity.UserProfile;
import uk.gov.justice.laa.portal.landingpage.entity.UserType;
import uk.gov.justice.laa.portal.landingpage.service.AppService;
import uk.gov.justice.laa.portal.landingpage.service.LoginService;
import uk.gov.justice.laa.portal.landingpage.service.MyAccountQueryService;
import uk.gov.justice.laa.portal.landingpage.service.UserService;

@Slf4j
@Controller
@RequestMapping("/home")
public class HomeController {

    private static final String FIRM_USER_MANAGER_ROLE = "Firm User Manager";

    private final LoginService loginService;
    private final UserService userService;
    private final AppService appService;
    private final ModelMapper mapper;
    private final MyAccountQueryService myAccountQueryService;
    private final DataApiFeatureFlagService dataApiFeatureFlagService;

    public HomeController(LoginService loginService, UserService userService,
            AppService appService, ModelMapper mapper, MyAccountQueryService myAccountQueryService,
            DataApiFeatureFlagService dataApiFeatureFlagService) {
        this.loginService = loginService;
        this.userService = userService;
        this.appService = appService;
        this.mapper = mapper;
        this.myAccountQueryService = myAccountQueryService;
        this.dataApiFeatureFlagService = dataApiFeatureFlagService;
    }

    @GetMapping("/my-account-details")
    public String myAccountDetails(Model model, Authentication authentication) {
        if (dataApiFeatureFlagService.isMyAccountDataApiEnabled()) {
            return myAccountDetailsFromApi(model);
        }
        return myAccountDetailsFromDatabase(model, authentication);
    }

    /**
     * Builds the page from a single {@code GET /queries/users/{userEntraObjectId}} call to
     * laa-data-user-api, using the Entra OID from the signed-in user's token. No entra_user,
     * user_profile, firm, office, app or app_role repository reads happen on this path, and no
     * per-app role or app-catalogue calls are made. {@code activeProfile} is always present for
     * any user able to reach this route.
     */
    private String myAccountDetailsFromApi(Model model) {
        UserView userView = myAccountQueryService.getMyAccount();
        UserAccountSummaryView account = userView.userAccount();
        UserProfileDetailView profile = userView.activeProfile();

        boolean isMultiFirmUser = Boolean.TRUE.equals(account.multiFirmUser());
        boolean isInternalUser = profile.userType() == uk.gov.justice.laa.datauserapi.contracts.domain.UserType.INTERNAL;
        List<AppRoleView> roles = profile.roles();
        boolean isUserManager = roles.stream().anyMatch(role -> FIRM_USER_MANAGER_ROLE.equals(role.name()));

        EntraUserDto user = EntraUserDto.builder()
                .firstName(account.firstName())
                .lastName(account.lastName())
                .fullName(account.firstName() + " " + account.lastName())
                .email(account.email())
                .multiFirmUser(isMultiFirmUser)
                .build();

        // Firm name/code is shown for multi-firm users only, per the API-backed page's AC.
        FirmDto firmDto = null;
        if (isMultiFirmUser && profile.firmName() != null) {
            firmDto = FirmDto.builder().name(profile.firmName()).code(profile.firmId()).build();
        }

        List<OfficeView> apiOffices = profile.offices();
        List<OfficeDto> offices = apiOffices == null ? List.of() : apiOffices.stream()
                .map(HomeController::toOfficeDto).toList();

        // Group roles by app, always showing the role name (the single-role "Access" fallback is removed).
        Map<String, List<String>> appAssignments = new LinkedHashMap<>();
        for (AppRoleView role : roles) {
            appAssignments.computeIfAbsent(role.appName(), key -> new ArrayList<>()).add(role.name());
        }

        populateModel(model, user, isMultiFirmUser, isUserManager, offices, firmDto, appAssignments,
                isInternalUser, profile.unrestrictedOfficeAccess());
        return "home/my-account-details";
    }

    private static OfficeDto toOfficeDto(OfficeView office) {
        return OfficeDto.builder()
                .code(office.officeId())
                .address(OfficeDto.AddressDto.builder()
                        .addressLine1(office.addressLine1())
                        .addressLine2(office.addressLine2())
                        .addressLine3(office.addressLine3())
                        .city(office.city())
                        .postcode(office.postCode())
                        .build())
                .build();
    }

    private String myAccountDetailsFromDatabase(Model model, Authentication authentication) {
        EntraUser entraUser = loginService.getCurrentEntraUser(authentication);
        Optional<UserProfile> currentUserProfileOptional = Optional.ofNullable(loginService.getCurrentProfile(authentication));
        EntraUserDto user = mapper.map(entraUser, EntraUserDto.class);
        boolean isMultiFirmUser = entraUser.isMultiFirmUser();

        // Default values which require a profile for users with no profiles.
        Map<String, List<String>> appAssignments = new HashMap<>();
        FirmDto firmDto = null;
        List<OfficeDto> offices = new ArrayList<>();
        boolean isUserManager = false;
        boolean isInternalUser = false;
        boolean unrestrictedOfficeAccess = false;

        if (currentUserProfileOptional.isPresent()) {
            UserProfile currentUserProfile = currentUserProfileOptional.get();
            Set<AppDto> userAssignedApps = userService.getUserAppsByUserId(currentUserProfile.getId().toString());
            List<AppRoleDto> userAssignedAppRoles = userService
                    .getUserAppRolesByUserId(currentUserProfile.getId().toString());
            List<String> accessPermission = List.of("Access");
            for (AppDto appDto : userAssignedApps) {
                Optional<App> optionalApp = appService.getById(UUID.fromString(appDto.getId()));
                if (optionalApp.isPresent()) {
                    App app = optionalApp.get();
                    List<String> appRoles = userAssignedAppRoles.stream()
                            .filter(ar -> ar.getApp().getName().equals(app.getName()))
                            .map(AppRoleDto::getName).toList();
                    if (app.getAppRoles().size() > 1) {
                        appAssignments.put(appDto.getName(), appRoles);
                    } else {
                        appAssignments.put(appDto.getName(), accessPermission);
                    }
                }
            }

            isUserManager = currentUserProfile.getAppRoles().stream()
                    .anyMatch(role -> FIRM_USER_MANAGER_ROLE.equals(role.getName()));
            Firm userFirm = currentUserProfile.getFirm();
            firmDto = userFirm != null ? mapper.map(userFirm, FirmDto.class) : null;
            Set<Office> userOffices = currentUserProfile.getOffices();
            offices = userOffices.stream().map(office -> mapper.map(office, OfficeDto.class)).toList();
            isInternalUser = currentUserProfile.getUserType().equals(UserType.INTERNAL);
            unrestrictedOfficeAccess = currentUserProfile.isUnrestrictedOfficeAccess();
        }

        populateModel(model, user, isMultiFirmUser, isUserManager, offices, firmDto, appAssignments,
                isInternalUser, unrestrictedOfficeAccess);
        return "home/my-account-details";
    }

    private void populateModel(Model model, EntraUserDto user, boolean isMultiFirmUser, boolean isUserManager,
            List<OfficeDto> offices, FirmDto firmDto, Map<String, List<String>> appAssignments,
            boolean isInternalUser, boolean unrestrictedOfficeAccess) {
        model.addAttribute("user", user);
        model.addAttribute("isMultiFirmUser", isMultiFirmUser);
        model.addAttribute("isUserManager", isUserManager);
        model.addAttribute("userOffices", offices);
        model.addAttribute("firm", firmDto);
        model.addAttribute("appAssignments", appAssignments);
        model.addAttribute("isInternalUser", isInternalUser);
        model.addAttribute("unrestrictedOfficeAccess", unrestrictedOfficeAccess);

        model.addAttribute(ModelAttributes.PAGE_TITLE, "My Account - " + user.getFullName());
    }

    /**
     * An expired/missing access token for the data API call means re-authenticating, same as
     * elsewhere in the app.
     */
    @ExceptionHandler(ClientAuthorizationRequiredException.class)
    public RedirectView handleClientAuthorizationRequired(ClientAuthorizationRequiredException ex) {
        return DataApiErrorResponses.reauthenticate(ex);
    }

    /**
     * 403/404 ("the signed-in user's account wasn't found") both show the existing not-authorised
     * page. 400 shows an error box on this same page, consistent with existing form validation
     * patterns. Anything else (including 502/503/504) shows the generic error page. Raw API
     * response content is never shown to the user.
     */
    @ExceptionHandler(UserDataApiClientException.class)
    public ModelAndView handleDataApiException(UserDataApiClientException ex) {
        int status = ex.getStatusCode();
        log.warn("My account details API call failed: status={}", status);
        if (status == 403 || status == 404) {
            return new ModelAndView(new RedirectView("/not-authorised", true));
        }
        if (status == 400) {
            ModelAndView mav = new ModelAndView("home/my-account-details", HttpStatus.BAD_REQUEST);
            mav.addObject("errorMessage", "We could not load your account details. Please try again.");
            mav.addObject("isMultiFirmUser", false);
            mav.addObject("isUserManager", false);
            mav.addObject("isInternalUser", false);
            mav.addObject("unrestrictedOfficeAccess", false);
            mav.addObject("firm", null);
            mav.addObject("appAssignments", Map.of());
            mav.addObject("userOffices", List.of());
            mav.addObject(ModelAttributes.PAGE_TITLE, "My Account");
            return mav;
        }
        ModelAndView mav = new ModelAndView("errors/error-generic", HttpStatus.INTERNAL_SERVER_ERROR);
        mav.addObject("errorTitle", "Sorry, there is a problem with the service");
        mav.addObject("errorMessage", "Unable to load your account details. Please try again later.");
        return mav;
    }

}
