# Usage examples:
# make run ARGS="4 articles.txt inputs.txt"

JAVAC ?= javac
JAVA  ?= java

# Java source files in this directory
SRCS := $(wildcard *.java)

# Jackson JAR files from lib/ directory
LIB_JARS := $(wildcard lib/*.jar)

# Build classpath: current dir + all JARs
CLASSPATH := .:$(subst $(eval) ,:,$(LIB_JARS))

.PHONY: all build run clean

all: build

build:
	$(JAVAC) -cp "$(CLASSPATH)" -d . $(SRCS)

run: build
	$(JAVA) -cp "$(CLASSPATH)" Tema1 $(ARGS)

clean:
	rm -f *.class
