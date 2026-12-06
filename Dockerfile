FROM eclipse-temurin:21-jdk-alpine@sha256:c07bb82e004a166b5d3d63b84ad70e2e822f228505e2e0c0b8dfdc2890d22f13 AS build
RUN apk upgrade --no-cache \
    && wget -q -O /tmp/maven.tar.gz https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.10.2/apache-maven-3.10.2-bin.tar.gz \
    && echo "8ba13121794243e604dbca50439f6ae649ce602675a167129556fd502947b249  /tmp/maven.tar.gz" | sha256sum -c - \
    && mkdir -p /opt/maven \
    && tar -xzf /tmp/maven.tar.gz -C /opt/maven --strip-components=1 \
    && rm /tmp/maven.tar.gz
WORKDIR /build
COPY pom.xml .
COPY src/ src/
RUN --mount=type=cache,target=/root/.m2/repository /opt/maven/bin/mvn -B -ntp -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre-alpine@sha256:5d7689f47d670aca766b9503a70bccc2d73b4eb9221ae8f714ae958313c4ce70
RUN apk upgrade --no-cache
WORKDIR /app
COPY --from=build /build/target/inventory-api-0.1.0.jar /app/inventory-api.jar
COPY LICENSE /app/LICENSE
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/inventory-api.jar"]
