$srcRoot = "D:\mcp-gateway\data-plane\src\main\java\com\mcpgateway"

# === Step 1: Fix package declarations for moved files ===

# transport/ files from cluster
Get-ChildItem "$srcRoot\transport\*.java" | ForEach-Object {
    (Get-Content $_.FullName -Raw) -replace 'package com\.mcpgateway\.cluster;', 'package com.mcpgateway.transport;' -replace 'package com\.mcpgateway\.mcp\.controller;', 'package com.mcpgateway.transport;' | Set-Content $_.FullName -NoNewline
}

# session/ files
Get-ChildItem "$srcRoot\session\*.java" | ForEach-Object {
    (Get-Content $_.FullName -Raw) -replace 'package com\.mcpgateway\.cluster;', 'package com.mcpgateway.session;' | Set-Content $_.FullName -NoNewline
}

# sync/ files
Get-ChildItem "$srcRoot\sync\*.java" | ForEach-Object {
    (Get-Content $_.FullName -Raw) -replace 'package com\.mcpgateway\.cluster;', 'package com.mcpgateway.sync;' | Set-Content $_.FullName -NoNewline
}

# tool/ root files
Get-ChildItem "$srcRoot\tool\*.java" | ForEach-Object {
    (Get-Content $_.FullName -Raw) -replace 'package com\.mcpgateway\.mcp\.tool;', 'package com.mcpgateway.tool;' -replace 'package com\.mcpgateway\.mcp\.converter;', 'package com.mcpgateway.tool;' -replace 'package com\.mcpgateway\.gateway\.model;', 'package com.mcpgateway.tool;' | Set-Content $_.FullName -NoNewline
}

# tool/handler/ files
Get-ChildItem "$srcRoot\tool\handler\*.java" | ForEach-Object {
    (Get-Content $_.FullName -Raw) -replace 'package com\.mcpgateway\.mcp\.tool\.handler;', 'package com.mcpgateway.tool.handler;' | Set-Content $_.FullName -NoNewline
}

# tool/client/ files
Get-ChildItem "$srcRoot\tool\client\*.java" | ForEach-Object {
    (Get-Content $_.FullName -Raw) -replace 'package com\.mcpgateway\.gateway\.client;', 'package com.mcpgateway.tool.client;' | Set-Content $_.FullName -NoNewline
}

# === Step 2: Fix imports in ALL java files (main + test) ===
$allJavaFiles = Get-ChildItem "D:\mcp-gateway\data-plane\src" -Recurse -Filter "*.java"

foreach ($file in $allJavaFiles) {
    $content = Get-Content $file.FullName -Raw
    $original = $content

    # --- cluster -> transport (specific classes) ---
    $content = $content -replace 'import com\.mcpgateway\.cluster\.McpTransportRequestProcessor;', 'import com.mcpgateway.transport.McpTransportRequestProcessor;'
    $content = $content -replace 'import com\.mcpgateway\.cluster\.SseSessionTransport;', 'import com.mcpgateway.transport.SseSessionTransport;'
    $content = $content -replace 'import com\.mcpgateway\.cluster\.McpPostResult;', 'import com.mcpgateway.transport.McpPostResult;'
    $content = $content -replace 'import com\.mcpgateway\.cluster\.McpGetResult;', 'import com.mcpgateway.transport.McpGetResult;'
    $content = $content -replace 'import com\.mcpgateway\.cluster\.McpDeleteResult;', 'import com.mcpgateway.transport.McpDeleteResult;'

    # --- cluster -> session (specific classes) ---
    $content = $content -replace 'import com\.mcpgateway\.cluster\.RedisSharedSessionManager;', 'import com.mcpgateway.session.RedisSharedSessionManager;'
    $content = $content -replace 'import com\.mcpgateway\.cluster\.RedisSessionRegistry;', 'import com.mcpgateway.session.RedisSessionRegistry;'
    $content = $content -replace 'import com\.mcpgateway\.cluster\.RedisSharedTransportProvider;', 'import com.mcpgateway.session.RedisSharedTransportProvider;'
    $content = $content -replace 'import com\.mcpgateway\.cluster\.SessionMetadata;', 'import com.mcpgateway.session.SessionMetadata;'

    # --- cluster -> sync (specific classes) ---
    $content = $content -replace 'import com\.mcpgateway\.cluster\.ClusterNodeId;', 'import com.mcpgateway.sync.ClusterNodeId;'
    $content = $content -replace 'import com\.mcpgateway\.cluster\.ClusterToolSyncMessage;', 'import com.mcpgateway.sync.ClusterToolSyncMessage;'
    $content = $content -replace 'import com\.mcpgateway\.cluster\.ClusterToolSyncPublisher;', 'import com.mcpgateway.sync.ClusterToolSyncPublisher;'
    $content = $content -replace 'import com\.mcpgateway\.cluster\.ClusterToolSyncListener;', 'import com.mcpgateway.sync.ClusterToolSyncListener;'

    # --- mcp.tool -> tool ---
    $content = $content -replace 'import com\.mcpgateway\.mcp\.tool\.ToolExecutionHandler;', 'import com.mcpgateway.tool.ToolExecutionHandler;'
    $content = $content -replace 'import com\.mcpgateway\.mcp\.tool\.McpToolRegistrationService;', 'import com.mcpgateway.tool.McpToolRegistrationService;'
    $content = $content -replace 'import com\.mcpgateway\.mcp\.tool\.DatabaseToolSpecificationProvider;', 'import com.mcpgateway.tool.DatabaseToolSpecificationProvider;'

    # --- mcp.converter -> tool ---
    $content = $content -replace 'import com\.mcpgateway\.mcp\.converter\.ToolDefinitionBuilder;', 'import com.mcpgateway.tool.ToolDefinitionBuilder;'

    # --- gateway.model -> tool ---
    $content = $content -replace 'import com\.mcpgateway\.gateway\.model\.ToolExecutionResult;', 'import com.mcpgateway.tool.ToolExecutionResult;'

    # --- mcp.tool.handler -> tool.handler ---
    $content = $content -replace 'import com\.mcpgateway\.mcp\.tool\.handler\.', 'import com.mcpgateway.tool.handler.'

    # --- gateway.client -> tool.client ---
    $content = $content -replace 'import com\.mcpgateway\.gateway\.client\.', 'import com.mcpgateway.tool.client.'

    if ($content -ne $original) {
        Set-Content $file.FullName -Value $content -NoNewline
        Write-Host "Updated: $($file.FullName)"
    }
}

Write-Host "`nDone! All package declarations and imports updated."
