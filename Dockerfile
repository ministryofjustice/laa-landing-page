FROM ghcr.io/ministryofjustice/laa-base-container-images/java:25-corretto-alpine@sha256:2bcee69cbc5dbadc9bddee8d8e7ef50f44d53965f2d998683a730675c06e66a2

USER root

# CVE-2024-58251 & Create a group and user to run the application
RUN apk update && \
    apk add --no-cache --upgrade openssl busybox zlib && \
    rm -rf /var/cache/apk/* && \
    addgroup --gid 10000 landingpage && \
    adduser --uid 10000 --ingroup landingpage --disabled-password --gecos "" landingpage

# Define a volume to safely store temporary files across restarts
VOLUME /tmp
WORKDIR /app

# Copy the JAR from the build output to the container
COPY build/libs/laa-landing-page.jar /app/application.jar

# Set the user to run the application
RUN chown -R landingpage:landingpage /app
USER 10000:10000

# Expose the application port
EXPOSE 8080

# Set the default command to run the application
CMD ["java", "-jar", "application.jar"]
