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
# 图片简历 OCR 需要 Tesseract 原生库与中文语言包
RUN apt-get update \
    && apt-get install -y --no-install-recommends tesseract-ocr tesseract-ocr-chi-sim \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8123
ENTRYPOINT ["java", "-jar", "app.jar"]
