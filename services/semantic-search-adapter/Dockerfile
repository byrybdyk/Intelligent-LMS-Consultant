FROM eclipse-temurin:17-alpine


COPY build/libs/semantic-search-adapter.war /app/app.war

CMD ["java", "-jar", "-Dspring.profiles.active=dev", "/app/app.war"]

