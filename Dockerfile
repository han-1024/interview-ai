# 阶段 1：使用 Maven + JDK 21 在容器内自动编译打包（服务器上无需手动安装 JDK/Maven）
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /build

# 先单独复制 pom.xml 利用 Docker 层缓存加速后续依赖构建
COPY pom.xml .
RUN mvn dependency:go-offline -B

# 复制源码并打包跳过测试
COPY src ./src
RUN mvn clean package -DskipTests -B

# 阶段 2：轻量级 JRE 21 运行镜像
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

ENV TZ=Asia/Shanghai
# 针对 2C4G 云服务器调优 JVM 内存，留足空间给同机的 MySQL 8、Redis 与后续 PgVector
ENV JAVA_OPTS="-Xms192m -Xmx512m -XX:+UseG1GC -XX:MaxGCPauseMillis=100"

COPY --from=builder /build/target/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
