.PHONY: all build test run demo clean

SRC_DIR := src/main/java
RES_DIR := src/main/resources
TEST_DIR := src/test/java
OUT_DIR := out/main
TEST_OUT := out/test
PORT ?= 8080

all: build test

build:
	@mkdir -p $(OUT_DIR)
	@find $(SRC_DIR) -name '*.java' > out/sources.txt
	@javac --release 17 -encoding UTF-8 -d $(OUT_DIR) @out/sources.txt
	@cp -r $(RES_DIR)/* $(OUT_DIR)/
	@echo "Build complete -> $(OUT_DIR)"

test: build
	@mkdir -p $(TEST_OUT)
	@find $(TEST_DIR) -name '*.java' > out/test_sources.txt
	@javac --release 17 -encoding UTF-8 -cp $(OUT_DIR) -d $(TEST_OUT) @out/test_sources.txt
	@java -cp $(OUT_DIR):$(TEST_OUT) io.aetherkeep.AllTests

run: build
	@java -cp $(OUT_DIR) io.aetherkeep.Main --port $(PORT)

demo: build
	@java -cp $(OUT_DIR) io.aetherkeep.Main --port $(PORT) --demo

clean:
	@rm -rf out build target
	@echo "Cleaned build artifacts."
