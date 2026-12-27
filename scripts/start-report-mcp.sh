#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
if [ ! -f target/mcp-classpath.txt ] || [ ! -f target/test-classes/com/orangehrm/reporting/ReportMcpServer.class ]; then
    echo "MCP server is not built. Follow the MCP setup instructions in README.md." >&2
    exit 1
fi
exec java -cp "target/test-classes:$(cat target/mcp-classpath.txt)" com.orangehrm.reporting.ReportMcpServer
