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

.PHONY: up build boot-run run run-dev stop


up:
	$(COMPOSE) $(COMPOSE_ARGS) up -d

build:
	$(GRADLE) clean bootJar

boot-run:
	$(GRADLE) clean bootRun

run:
	$(MAKE) build
	$(COMPOSE) $(COMPOSE_ARGS) --profile monitoring up -d --build

run-dev:
	$(MAKE) up
	$(MAKE) boot-run

stop:
	$(COMPOSE) $(COMPOSE_ARGS) --profile "*" down