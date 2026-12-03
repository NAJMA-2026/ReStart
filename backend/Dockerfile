FROM eclipse-temurin:21-jdk
WORKDIR /app
COPY src ./src
RUN javac -d bin src/restart/*.java src/restart/exception/*.java src/restart/model/*.java src/restart/service/*.java
CMD ["java", "-cp", "bin", "restart.ReStartServer"]