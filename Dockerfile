FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY Project/Server/src/ server/
COPY Project/Bump/src/ bump/
COPY Project/Client/src/ client/
RUN javac --release 25 -d /classes server/*.java bump/*.java client/*.java

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /classes/ ./
ENTRYPOINT ["java"]
