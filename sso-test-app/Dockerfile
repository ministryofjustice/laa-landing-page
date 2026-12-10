FROM ghcr.io/ministryofjustice/laa-base-container-images/java:25-corretto-alpine

USER root

# CVE-2024-58251 & create a group and user to run the application
RUN apk update && \
    apk add --no-cache --upgrade openssl busybox zlib && \
    rm -rf /var/cache/apk/* && \
    addgroup --gid 10000 ssotest && \
    adduser --uid 10000 --ingroup ssotest --disabled-password --gecos "" ssotest

# Define a volume to safely store temporary files across restarts
VOLUME /tmp
WORKDIR /app

# Build from the repository root: docker build -f sso-test-app/Dockerfile .
COPY sso-test-app/build/libs/sso-test-app.jar /app/application.jar

RUN chown -R ssotest:ssotest /app
USER 10000:10000

EXPOSE 8080

CMD ["java", "-jar", "application.jar"]
