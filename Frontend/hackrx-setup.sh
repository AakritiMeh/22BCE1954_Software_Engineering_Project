#!/bin/bash

# Global HackRX CLI Installer
# Installs the fixed CLI script to /usr/local/bin/hackrx

set -e

# Colors
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

print_status() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

print_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

print_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

print_status "Installing HackRX CLI to /usr/local/bin..."

# Check if we can write to /usr/local/bin
if [[ ! -w "/usr/local/bin" ]]; then
    print_status "Need sudo permissions to install to /usr/local/bin"
    if ! sudo -n true 2>/dev/null; then
        print_status "Please enter your password to continue installation:"
    fi
fi

# Create the fixed CLI script directly in /usr/local/bin
print_status "Creating hackrx command in /usr/local/bin..."

sudo tee /usr/local/bin/hackrx > /dev/null << 'HACKRX_CLI_SCRIPT'
#!/bin/bash

# HackRX CLI Tool v1.1 - Fixed JSON Escaping
# Usage: hackrx run <pdf_path>

set -e

# Colors
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
CYAN='\033[0;36m'
PURPLE='\033[0;35m'
NC='\033[0m'

# Configuration
HACKRX_SERVER_URL="${HACKRX_SERVER_URL:-http://localhost:3000}"
HACKRX_UPLOAD_ENDPOINT="$HACKRX_SERVER_URL/hackrx/upload"
HACKRX_RUN_ENDPOINT="$HACKRX_SERVER_URL/hackrx/run"
HACKRX_HEALTH_ENDPOINT="$HACKRX_SERVER_URL/hackrx/health"

print_banner() {
    echo -e "${CYAN}"
    echo "╔══════════════════════════════════════╗"
    echo "║            HackRX CLI v1.1           ║"
    echo "║        RAG-powered PDF Q&A           ║"
    echo "╚══════════════════════════════════════╝"
    echo -e "${NC}"
}

print_help() {
    echo -e "${YELLOW}Usage:${NC}"
    echo "  hackrx run <pdf_path>    - Start interactive Q&A with a PDF"
    echo "  hackrx help             - Show this help message"
    echo ""
    echo -e "${YELLOW}Environment Variables:${NC}"
    echo "  HACKRX_SERVER_URL       - Server URL (default: http://localhost:3000)"
    echo ""
    echo -e "${YELLOW}Examples:${NC}"
    echo "  hackrx run ./document.pdf"
    echo "  hackrx run /home/user/policy.pdf"
}

# Safe JSON creation using jq if available, otherwise manual escaping
create_json_payload() {
    local documents="$1"
    local question="$2"
    
    if command -v jq &> /dev/null; then
        # Use jq for safe JSON creation
        jq -n --arg docs "$documents" --arg quest "$question" '{documents: $docs, questions: [$quest]}'
    else
        # Manual escaping - remove control characters and escape quotes
        local clean_question
        clean_question=$(echo "$question" | tr -d '\000-\037\177-\377' | sed 's/\\/\\\\/g' | sed 's/"/\\"/g')
        cat << EOF
{
    "documents": "$documents",
    "questions": ["$clean_question"]
}
EOF
    fi
}

parse_json_field() {
    local json="$1"
    local field="$2"
    
    if command -v jq &> /dev/null; then
        echo "$json" | jq -r ".$field // empty"
    else
        echo "$json" | grep -o "\"$field\":\"[^\"]*\"" | cut -d'"' -f4 2>/dev/null || echo ""
    fi
}

parse_json_array_first() {
    local json="$1"
    local field="$2"
    
    if command -v jq &> /dev/null; then
        echo "$json" | jq -r ".$field[0] // empty"
    else
        echo "$json" | grep -o "\"$field\":\s*\[\s*\"[^\"]*\"" | sed "s/\"$field\":\s*\[\s*\"//" | sed 's/"$//' 2>/dev/null || echo ""
    fi
}

upload_pdf() {
    local pdf_path="$1"
    
    echo -e "${BLUE}[INFO]${NC} Uploading PDF to server..." >&2  # Goes to stderr
  
    
    local response
    response=$(curl -s -w "\n%{http_code}" -X POST -F "file=@$pdf_path" "$HACKRX_UPLOAD_ENDPOINT" 2>/dev/null || echo -e "\n000")
    
    local http_code
    http_code=$(echo "$response" | tail -n1)
    local body
    body=$(echo "$response" | head -n -1)
    
    if [[ "$http_code" != "200" ]]; then
        echo -e "${RED}[ERROR]${NC} Failed to upload PDF (HTTP $http_code)"
        if [[ -n "$body" ]]; then
            local error_msg
            error_msg=$(parse_json_field "$body" "error")
            if [[ -n "$error_msg" ]]; then
                echo -e "${RED}[ERROR]${NC} $error_msg"
            fi
        fi
        return 1
    fi
    
    local file_url
    file_url=$(parse_json_field "$body" "url")
    
    if [[ -z "$file_url" ]]; then
        echo -e "${RED}[ERROR]${NC} Failed to get file URL from server response"
        return 1
    fi
    
    echo "$file_url"
}

ask_question() {
    local file_url="$1"
    local question="$2"
    
    # Create properly escaped JSON payload
    local json_payload
    json_payload=$(create_json_payload "$file_url" "$question")
    
    local response
    response=$(curl -s -w "\n%{http_code}" -X POST \
        -H "Content-Type: application/json" \
        -d "$json_payload" \
        "$HACKRX_RUN_ENDPOINT" 2>/dev/null || echo -e "\n000")
    
    local http_code
    http_code=$(echo "$response" | tail -n1)
    local body
    body=$(echo "$response" | head -n -1)
    
    if [[ "$http_code" != "200" ]]; then
        echo -e "${RED}[ERROR]${NC} Failed to get response from server (HTTP $http_code)"
        if [[ -n "$body" ]] && [[ "$body" != "000" ]]; then
            echo -e "${YELLOW}[DEBUG]${NC} Server response: $body"
        fi
        return 1
    fi
    
    local answer
    answer=$(parse_json_array_first "$body" "answers")
    
    if [[ -z "$answer" ]]; then
        echo "No answer received"
        return 1
    fi
    
    echo "$answer"
}

loading_animation() {
    local pid=$1
    local delay=0.1
    local spinstr='|/-\'
    while ps -p $pid > /dev/null 2>&1; do
        local temp=${spinstr#?}
        printf " [%c]  " "$spinstr"
        spinstr=$temp${spinstr%"$temp"}
        sleep $delay
        printf "\b\b\b\b\b\b"
    done
    printf "    \b\b\b\b"
}

interactive_mode() {
    local file_url="$1"
    local pdf_name="$2"
    
    echo -e "${GREEN}✓ PDF processed successfully!${NC}"
    echo -e "${CYAN}╔══════════════════════════════════════╗"
    echo -e "║         Interactive Q&A Mode         ║"
    echo -e "╚══════════════════════════════════════╝${NC}"
    echo -e "${PURPLE}Document: ${NC}$pdf_name"
    echo ""
    echo "Type your questions below. Available commands:"
    echo -e "  ${YELLOW}quit, exit, q${NC} - Exit the program"
    echo -e "  ${YELLOW}help${NC}         - Show this help"
    echo -e "  ${YELLOW}clear${NC}        - Clear screen"
    echo "─────────────────────────────────────────────────"
    
    while true; do
        echo -ne "${CYAN}❓ Question: ${NC}"
        read -r question
        
        case "${question,,}" in
            "quit"|"exit"|"q")
                echo -e "${YELLOW}[INFO]${NC} Goodbye!"
                break
                ;;
            "help")
                echo -e "${YELLOW}Available commands:${NC}"
                echo "  quit, exit, q - Exit the program"
                echo "  help         - Show this help"
                echo "  clear        - Clear screen"
                continue
                ;;
            "clear")
                clear
                print_banner
                echo -e "${PURPLE}Document: ${NC}$pdf_name"
                echo "─────────────────────────────────────────────────"
                continue
                ;;
            "")
                continue
                ;;
        esac
        
        echo -ne "${BLUE}[INFO]${NC} Processing"
        
        {
            sleep 0.5
            answer=$(ask_question "$file_url" "$question")
            echo "$answer" > /tmp/hackrx_answer_$$
            echo $? > /tmp/hackrx_status_$$
        } &
        
        loading_animation $!
        wait
        
        local status
        status=$(cat /tmp/hackrx_status_$$ 2>/dev/null || echo "1")
        local answer
        answer=$(cat /tmp/hackrx_answer_$$ 2>/dev/null || echo "Failed to get answer")
        
        rm -f /tmp/hackrx_answer_$$ /tmp/hackrx_status_$$
        
        echo -ne "\r${BLUE}[INFO]${NC} Processing... Done!    \n"
        
        if [[ "$status" == "0" ]]; then
            echo -e "${GREEN}💡 Answer:${NC} $answer"
        else
            echo -e "${RED}[ERROR]${NC} $answer"
        fi
        
        echo "─────────────────────────────────────────────────"
    done
}

check_server() {
    echo -ne "${BLUE}[INFO]${NC} Checking server connection..."
    
    if curl -s --connect-timeout 5 "$HACKRX_HEALTH_ENDPOINT" > /dev/null 2>&1; then
        echo -e "\r${GREEN}[INFO]${NC} Server is running                    "
        return 0
    else
        echo -e "\r${RED}[ERROR]${NC} Server is not running               "
        echo -e "${YELLOW}[HELP]${NC} Please start your Spring Boot application first"
        echo -e "${YELLOW}[HELP]${NC} Server should be available at: $HACKRX_SERVER_URL"
        return 1
    fi
}

main() {
    if [[ $# -eq 0 ]]; then
        print_banner
        print_help
        exit 0
    fi
    
    case "$1" in
        "help"|"-h"|"--help")
            print_banner
            print_help
            ;;
        "run")
            if [[ $# -ne 2 ]]; then
                echo -e "${RED}[ERROR]${NC} Please specify a PDF path"
                echo "Usage: hackrx run <pdf_path>"
                exit 1
            fi
            
            pdf_path="$2"
            
            if [[ ! -f "$pdf_path" ]]; then
                echo -e "${RED}[ERROR]${NC} File not found: $pdf_path"
                exit 1
            fi
            
            if ! file "$pdf_path" | grep -qi "pdf"; then
                echo -e "${RED}[ERROR]${NC} File is not a PDF: $pdf_path"
                exit 1
            fi
            
            local file_size
            file_size=$(stat -f%z "$pdf_path" 2>/dev/null || stat -c%s "$pdf_path" 2>/dev/null || echo "0")
            if [[ "$file_size" -gt 52428800 ]]; then
                echo -e "${YELLOW}[WARNING]${NC} File is quite large ($(( file_size / 1024 / 1024 ))MB). This may take a while..."
            fi
            
            print_banner
            echo -e "${BLUE}[INFO]${NC} Processing PDF: $(basename "$pdf_path")"
            
            if ! check_server; then
                exit 1
            fi
            
            file_url=$(upload_pdf "$pdf_path")
            if [[ $? -ne 0 ]]; then
                exit 1
            fi
            
            interactive_mode "$file_url" "$(basename "$pdf_path")"
            ;;
        *)
            echo -e "${RED}[ERROR]${NC} Unknown command: $1"
            echo "Run 'hackrx help' for usage information"
            exit 1
            ;;
    esac
}

main "$@"
HACKRX_CLI_SCRIPT

# Make it executable
sudo chmod +x /usr/local/bin/hackrx

print_success "HackRX CLI installed successfully!"
echo ""
print_status "The command 'hackrx' is now available globally"
print_status "Test it with: hackrx run /path/to/your/document.pdf"

# Verify installation
if command -v hackrx &> /dev/null; then
    print_success "Installation verified - 'hackrx' command is working"
    hackrx help
else
    print_error "Installation failed - 'hackrx' command not found"
    exit 1
fi
