# HackRX CLI Installation Guide

## Prerequisites

Make sure you have the following installed on your Ubuntu system:

```bash
sudo apt update
sudo apt install curl file jq
```

- `curl`: For making HTTP requests
- `file`: For file type detection
- `jq`: For JSON parsing (recommended but optional)

## Backend Setup

1. **Updat your** `application.properties`:

- add all the unset API keys in the `application.properties` file in backend

```properties
# File upload settings
spring.servlet.multipart.enabled=true
spring.servlet.multipart.max-file-size=50MB
spring.servlet.multipart.max-request-size=50MB
```

2. **Start your Spring Boot application**:

```bash
mvn spring-boot:run
# or
./mvnw spring-boot:run
```

The server should start on `http://localhost:3000` (or your configured port).

## CLI Installation

1. **Make the setup script executable and run it**:

```bash
chmod +x setup-hackrx-cli.sh
./setup-hackrx-cli.sh
```

2. **If you don't have sudo access**, the script will install to `~/.local/bin`. Make sure this is in your PATH:

```bash
echo 'export PATH="$HOME/.local/bin:$PATH"' >> ~/.bashrc
source ~/.bashrc
```

## Usage

### Basic Usage

```bash
# Start interactive Q&A with a PDF
hackrx run /path/to/your/document.pdf

# Show help
hackrx help
```

### Example Session

```bash
$ hackrx run ./policy.pdf
╔══════════════════════════════════════╗
║            HackRX CLI v1.0           ║
║        RAG-powered PDF Q&A           ║
╚══════════════════════════════════════╝

[INFO] Processing PDF: policy.pdf
[INFO] Server is running
[INFO] Uploading PDF to server...
✓ PDF processed successfully!

╔══════════════════════════════════════╗
║         Interactive Q&A Mode         ║
╚══════════════════════════════════════╝
Document: policy.pdf

Type your questions below. Available commands:
  quit, exit, q - Exit the program
  help         - Show this help
  clear        - Clear screen
─────────────────────────────────────────────────

❓ Question: What does the policy cover?
[INFO] Processing... Done!
💡 Answer: The policy covers Allopathy and AYUSH treatments, In-patient Treatment, Pre-Hospitalisation (30 days), and Post Hospitalisation (60 days)...

❓ Question: quit
[INFO] Goodbye!
```

### Interactive Commands

While in Q&A mode, you can use these commands:

- `quit`, `exit`, `q` - Exit the program
- `help` - Show available commands
- `clear` - Clear the screen

### Environment Variables

You can customize the CLI behavior with environment variables:

```bash
# Change server URL
export HACKRX_SERVER_URL="http://localhost:8080"
hackrx run document.pdf

# Or set it for a single command
HACKRX_SERVER_URL="http://localhost:8080" hackrx run document.pdf
```

## Features

- **Smart PDF Processing**: Automatically detects and validates PDF files
- **Caching**: Documents are cached in Pinecone to avoid reprocessing
- **Interactive Mode**: Ask multiple questions without reprocessing the document
- **Pretty Output**: Colorized output with loading animations
- **Error Handling**: Clear error messages with helpful suggestions
- **File Size Warnings**: Warns about large files that may take time to process
- **Server Health Checks**: Automatically verifies server connectivity

## Troubleshooting

### Server Not Running

```
[ERROR] Server is not running
[HELP] Please start your Spring Boot application first
```

**Solution**: Start your Spring Boot application with `mvn spring-boot:run`

### File Not Found

```
[ERROR] File not found: /path/to/file.pdf
```

**Solution**: Check the file path and ensure the file exists

### Not a PDF File

```
[ERROR] File is not a PDF: /path/to/file.txt
```

**Solution**: Ensure you're providing a valid PDF file

### Upload Failed

```
[ERROR] Failed to upload PDF (HTTP 413)
```

**Solution**: The file might be too large. The current limit is 50MB.

### Missing Dependencies

```
[ERROR] Missing required dependencies: curl jq
```

**Solution**: Install missing packages with `sudo apt install curl jq file`

## API Endpoints

The backend now exposes these endpoints:

- `POST /hackrx/upload` - Upload a PDF file
- `POST /hackrx/run` - Process questions (existing endpoint)
- `GET /hackrx/health` - Health check endpoint
- `GET /hackrx/files/{fileId}` - Get file information

## Development Notes

- The CLI uploads files to `/hackrx/upload` and receives a file ID
- This file ID is used as the "documents" parameter in the existing API
- The `DocumentService` now supports both URLs and local file paths
- Temporary files are managed automatically
- The system maintains backward compatibility with URL-based requests
