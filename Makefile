ENV_FILE := environment/.env

ifneq (,$(wildcard $(ENV_FILE)))
    include $(ENV_FILE)
    export
endif

# OS detection
ifeq ($(OS),Windows_NT)
    GRADLE := gradlew.bat
else
    UNAME_S := $(shell uname -s)
    GRADLE := ./gradlew
endif

# Docker configuration
COMPOSE := docker compose
COMPOSE_FILE := environment/docker-compose.yaml
PROJECT := payment-processor
COMPOSE_ARGS := --env-file $(ENV_FILE) -f $(COMPOSE_FILE) -p $(PROJECT)

.DEFAULT_GOAL := run

.PHONY: up build boot-run run run-dev load-test stop


up:
	$(COMPOSE) $(COMPOSE_ARGS) up -d

build:
	$(GRADLE) clean bootJar

boot-run:
	$(GRADLE) bootRun

run:
	$(MAKE) build
	$(COMPOSE) $(COMPOSE_ARGS) --profile monitoring up -d

run-dev:
	$(MAKE) build
	$(MAKE) up
	$(MAKE) boot-run

load-test:
	$(MAKE) build
	$(COMPOSE) --env-file $(ENV_FILE) -f environment/docker-compose.load.yaml  -p $(PROJECT) up -d --build

stop:
	$(COMPOSE) $(COMPOSE_ARGS) --profile "*" down