.PHONY: proto tidy build clean

PROTO_DIR := proto
PROTO_FILE := $(PROTO_DIR)/movie.proto

proto:
	protoc \
		--go_out=$(PROTO_DIR) --go_opt=paths=source_relative \
		--go-grpc_out=$(PROTO_DIR) --go-grpc_opt=paths=source_relative \
		-I$(PROTO_DIR) \
		$(PROTO_FILE)

tidy:
	go mod tidy

build: proto tidy
	go build ./...

clean:
	rm -f $(PROTO_DIR)/*.pb.go

install-tools:
	brew install protobuf
	go install google.golang.org/protobuf/cmd/protoc-gen-go@latest
	go install google.golang.org/grpc/cmd/protoc-gen-go-grpc@latest
