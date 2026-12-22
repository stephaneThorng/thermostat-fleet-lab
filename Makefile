# The lab's everyday commands, in one place: `make` lists them.
# Needs GNU make and a POSIX shell: Linux, macOS, WSL, or Git Bash on Windows (make: `scoop install make`).
# The image is tagged with the short commit sha, and every docker compose command gets it as LAB_VERSION.

export LAB_VERSION := $(shell git rev-parse --short HEAD)

TEST ?= ArchitectureTest
SERVICE ?=
DURATION ?= 2m
RATE ?= 10

.DEFAULT_GOAL := help
.PHONY: help test format verify run package image up down ps logs load seed

help: ## List the commands
	@awk 'BEGIN {FS = ":.*## "} /^[a-z-]+:.*## / {printf "  make %-8s %s\n", $$1, $$2}' $(MAKEFILE_LIST)

test: ## Run one test class while iterating (make test TEST=InboxTest)
	./mvnw test -Dtest=$(TEST)

format: ## Format the code (the build fails on unformatted code)
	./mvnw spotless:apply

verify: ## Full build, to declare a change done: format check, tests, ArchUnit, Testcontainers, JaCoCo
	./mvnw verify

run: ## Run the application alone, MariaDB and RabbitMQ in containers
	./mvnw spring-boot:test-run

package: ## Build the jar, without the tests
	./mvnw package -DskipTests

image: package ## Build the image lab:<short sha>
	docker build -t lab:$(LAB_VERSION) .

up: image ## Start the whole lab (two instances, HAProxy, MariaDB, RabbitMQ, monitoring, ELK); needs .env
	docker compose up -d --wait

down: ## Stop the lab, keeping the data (docker compose down -v also deletes the volumes)
	docker compose down

ps: ## State of the lab's containers
	docker compose ps -a

logs: ## Follow the logs, of every service or of one (make logs SERVICE=app-1)
	docker compose logs -f --tail 100 $(SERVICE)

load: ## Send traffic through HAProxy (make load DURATION=10m RATE=50)
	docker compose run --rm -e DURATION=$(DURATION) -e RATE=$(RATE) load

seed: ## Insert 2 million installations for the slow query exercise (about 3 minutes)
	docker compose exec -T mariadb sh -c 'mariadb -u"$$MARIADB_USER" -p"$$MARIADB_PASSWORD" "$$MARIADB_DATABASE"' \
		< scripts/seed-installations.sql
