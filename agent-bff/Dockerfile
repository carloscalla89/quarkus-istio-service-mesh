# Imagen native de agent-bff (se compila antes con:
#   mvn -DskipTests package -Dnative -Dquarkus.native.container-build=true )
FROM registry.access.redhat.com/ubi9/ubi-minimal:latest
WORKDIR /opt/app
COPY target/*-runner /opt/app/application
RUN chmod 775 /opt/app/application
EXPOSE 8080
USER 1001
ENTRYPOINT ["/opt/app/application", "-Dquarkus.http.host=0.0.0.0"]
