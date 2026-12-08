# Container image of the Hiscores server for Google Cloud Run.
#
# Cloud Build builds it from the context that `gradlew :server:dockerBuildContext` stages in server/build/docker:
#   gcloud builds submit --project={{gcp-project}} --tag={{image}} server/build/docker
# Run it locally, with a reachable MariaDB:
#   docker run --rm -p 8080:8080 -e HISCORES_DB_JDBC_URL=jdbc:mariadb://{{host}}:3306/hiscores -e HISCORES_DB_PASSWORD={{password}} {{image}}
#
# File system: /app holds bin/, lib/, webapp/, admin/, and CHANGELOG.md of the installDist layout.
# Port: 8080, the server default, which the Cloud Run service declares with --port.
# Actions: the default `start`; Cloud Run jobs pass `upgrade-repository` as the argument.

# Keep the major version in sync with the Gradle toolchain in server/build.gradle.
FROM eclipse-temurin:25-jre

WORKDIR /app
COPY app/ /app/
RUN groupadd --system hiscores && useradd --system --gid hiscores --no-create-home hiscores \
    && chmod +x /app/bin/hiscores
USER hiscores

# Settings that do not vary per environment; Cloud Run adds the database, Auth, and secret settings.
ENV HISCORES_PORT=8080
ENV HISCORES_WEBAPP_DIR=/app/webapp
ENV HISCORES_ADMIN_DIR=/app/admin
ENV HISCORES_CHANGELOG_FILE=/app/CHANGELOG.md

EXPOSE 8080
ENTRYPOINT ["/app/bin/hiscores"]
CMD ["start"]
