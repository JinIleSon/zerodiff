# 1단계: 빌드
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package

# 2단계: 실행 (무료 인스턴스 메모리 512MB에 맞춰 힙 제한)
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/zerodiff-*.jar app.jar
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
