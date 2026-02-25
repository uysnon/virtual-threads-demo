FROM eclipse-temurin:21-jre

WORKDIR /app

#сделано через volume
#COPY build/libs/virtual-threads-demo-1.0.0.jar app.jar

ENTRYPOINT ["java", "-jar", "app.jar"]