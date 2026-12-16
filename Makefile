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

.PHONY: up down gradle-build boot-run run run-dev


up:
	$(COMPOSE) $(COMPOSE_ARGS) up -d

down:
	$(COMPOSE) $(COMPOSE_ARGS) --profile "*" down


gradle-build:
	$(GRADLE) clean build -x test

boot-run:
	$(GRADLE) bootRun


run:
	$(MAKE) gradle-build
	$(COMPOSE) $(COMPOSE_ARGS) --profile monitoring up -d

run-dev:
	$(MAKE) gradle-build
	$(MAKE) up
	$(MAKE) boot-run