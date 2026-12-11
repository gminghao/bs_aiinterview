# bs_aiinterview 后端镜像（多阶段构建，JDK 21）
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml settings.xml ./
# mvnw 经 Git 同步后可执行位可能丢失，先显式加权再跑
RUN chmod +x mvnw && ./mvnw -s settings.xml -q dependency:go-offline -DskipTests || true
COPY src src
RUN ./mvnw -s settings.xml -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8123
ENTRYPOINT ["java", "-jar", "app.jar"]
