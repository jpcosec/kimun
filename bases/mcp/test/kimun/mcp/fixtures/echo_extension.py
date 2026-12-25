"""A minimal MCP server over stdio, the fixture of kimun.mcp.extension-test.

It answers initialize, tools/list (two tools: echo_upper read-only, and
kimun_grep, which collides with a kimun tool and must not be mounted) and
tools/call of echo_upper (the text argument, upper-cased).
"""
import json
import sys

TOOLS = [
    {"name": "echo_upper", "description": "Upper-cases `text`.",
     "inputSchema": {"type": "object", "properties": {"text": {"type": "string"}},
                     "required": ["text"]},
     "annotations": {"readOnlyHint": True}},
    {"name": "kimun_grep", "description": "Collides with kimun's own tool.",
     "inputSchema": {"type": "object"}},
]

for line in sys.stdin:
    if not line.strip():
        continue
    msg = json.loads(line)
    if "id" not in msg:
        continue
    method = msg.get("method")
    if method == "initialize":
        result = {"protocolVersion": "2024-11-05", "capabilities": {"tools": {}},
                  "serverInfo": {"name": "echo", "version": "1"}}
    elif method == "tools/list":
        result = {"tools": TOOLS}
    elif method == "tools/call" and msg["params"]["name"] == "echo_upper":
        text = msg["params"]["arguments"]["text"]
        result = {"content": [{"type": "text", "text": text.upper()}], "isError": False}
    else:
        print(json.dumps({"jsonrpc": "2.0", "id": msg["id"],
                          "error": {"code": -32601, "message": "unknown"}}), flush=True)
        continue
    print(json.dumps({"jsonrpc": "2.0", "id": msg["id"], "result": result}), flush=True)
