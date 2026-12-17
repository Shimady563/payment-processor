FROM gradle:jdk25-alpine
WORKDIR /application
COPY . .
ENTRYPOINT ["gradle", ":load-test:clean", ":load-test:gatlingRun", "-Dgatling.simulationClass=com.shimady.loadtest.MixedLoadSimulation"]
