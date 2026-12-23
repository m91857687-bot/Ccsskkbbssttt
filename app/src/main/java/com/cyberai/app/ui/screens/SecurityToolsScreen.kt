package com.cyberai.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cyberai.app.R
import com.cyberai.app.data.CryptoAndCodecTools
import com.cyberai.app.data.CspPolicyBuilder
import com.cyberai.app.data.CvssAttackComplexity
import com.cyberai.app.data.CvssAttackVector
import com.cyberai.app.data.CvssCalculator
import com.cyberai.app.data.CvssImpact
import com.cyberai.app.data.CvssPrivilegesRequired
import com.cyberai.app.data.CvssScope
import com.cyberai.app.data.CvssSeverity
import com.cyberai.app.data.CvssUserInteraction
import com.cyberai.app.data.HeaderAndEntropyAnalyzer
import com.cyberai.app.data.JwtInspector
import com.cyberai.app.data.SecretRedactor
import com.cyberai.app.ui.components.CodeBlockCard
import com.cyberai.app.ui.theme.LocalCyberColors
import java.util.Locale

@Composable
fun SecurityToolsScreen(
    isArabic: Boolean,
    showMenuButton: Boolean,
    hasBottomBar: Boolean = false,
    onOpenDrawer: () -> Unit,
    onAskAiWithPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cyberColors = LocalCyberColors.current
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(cyberColors.backgroundDeep)
            .statusBarsPadding()
            .let { if (hasBottomBar) it else it.navigationBarsPadding() }
            .imePadding()
    ) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showMenuButton) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier.testTag("open_drawer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Menu,
                            contentDescription = stringResource(R.string.cd_open_drawer),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Spacer(Modifier.width(12.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.security_tools_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.security_tools_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 8.dp,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(stringResource(R.string.tool_tab_jwt)) },
                modifier = Modifier.testTag("tool_tab_jwt")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(stringResource(R.string.tool_tab_cvss)) },
                modifier = Modifier.testTag("tool_tab_cvss")
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(stringResource(R.string.tool_tab_headers)) },
                modifier = Modifier.testTag("tool_tab_headers")
            )
            Tab(
                selected = selectedTab == 3,
                onClick = { selectedTab = 3 },
                text = { Text(stringResource(R.string.tool_tab_codec)) },
                modifier = Modifier.testTag("tool_tab_codec")
            )
            Tab(
                selected = selectedTab == 4,
                onClick = { selectedTab = 4 },
                text = { Text(stringResource(R.string.tool_tab_csp)) },
                modifier = Modifier.testTag("tool_tab_csp")
            )
        }

        HorizontalDivider(color = cyberColors.borderSubtle)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            when (selectedTab) {
                0 -> JwtInspectorTab(
                    isArabic = isArabic,
                    onAskAiWithPrompt = onAskAiWithPrompt,
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxSize()
                )
                1 -> CvssCalculatorTab(
                    isArabic = isArabic,
                    onAskAiWithPrompt = onAskAiWithPrompt,
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxSize()
                )
                2 -> HeadersAndEntropyTab(
                    isArabic = isArabic,
                    onAskAiWithPrompt = onAskAiWithPrompt,
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxSize()
                )
                3 -> CodecAndHashTab(
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxSize()
                )
                else -> CspAndScannerTab(
                    isArabic = isArabic,
                    onAskAiWithPrompt = onAskAiWithPrompt,
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxSize()
                )
            }
        }
    }
}

@Composable
private fun JwtInspectorTab(
    isArabic: Boolean,
    onAskAiWithPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cyberColors = LocalCyberColors.current
    var rawJwt by remember { mutableStateOf("") }
    val inspection = remember(rawJwt) { JwtInspector.inspect(rawJwt) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cyberColors.surfaceElevated,
                border = BorderStroke(1.dp, cyberColors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.jwt_inspector_heading),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = stringResource(R.string.jwt_inspector_local_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = cyberColors.textMuted
                    )
                    OutlinedTextField(
                        value = rawJwt,
                        onValueChange = { rawJwt = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("jwt_input"),
                        minLines = 3,
                        maxLines = 6,
                        placeholder = { Text("eyJhbGciOi...") },
                        trailingIcon = {
                            if (rawJwt.isNotEmpty()) {
                                IconButton(onClick = { rawJwt = "" }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.clear),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    )
                    OutlinedButton(
                        onClick = {
                            rawJwt = "eyJhbGciOiJub25lIiwidHlwIjoiSldUIn0.eyJzdWIiOiIxMjM0NTY3ODkwIiwicm9sZSI6ImFkbWluIn0."
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(stringResource(R.string.load_sample_insecure_jwt))
                    }
                }
            }
        }

        if (rawJwt.isNotBlank()) {
            item {
                if (!inspection.validStructure) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = cyberColors.dangerContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = inspection.error ?: "Invalid JWT",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.testTag("jwt_inspection_results")
                    ) {
                        if (inspection.warnings.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = cyberColors.surfaceElevated,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    inspection.warnings.forEach { warn ->
                                        Row(verticalAlignment = Alignment.Top) {
                                            Icon(
                                                imageVector = Icons.Outlined.Warning,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = warn,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        CodeBlockCard(language = "json (header)", code = inspection.headerJson)
                        CodeBlockCard(language = "json (payload)", code = inspection.payloadJson)

                        Button(
                            onClick = {
                                val sanitizedPayload = SecretRedactor.redact(inspection.payloadJson).sanitizedText
                                val prompt = if (isArabic) {
                                    "راجع بنية JWT التالية (دون التوقيع) واشرح المخاطر الأمنية وإصلاحها:\nHeader:\n```json\n${inspection.headerJson}\n```\nPayload:\n```json\n$sanitizedPayload\n```"
                                } else {
                                    "Audit this JWT structure (signature omitted) and explain security findings and remediation:\nHeader:\n```json\n${inspection.headerJson}\n```\nPayload:\n```json\n$sanitizedPayload\n```"
                                }
                                onAskAiWithPrompt(prompt)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.ask_ai_audit_structure))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CvssCalculatorTab(
    isArabic: Boolean,
    onAskAiWithPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cyberColors = LocalCyberColors.current
    var av by remember { mutableStateOf(CvssAttackVector.NETWORK) }
    var ac by remember { mutableStateOf(CvssAttackComplexity.LOW) }
    var pr by remember { mutableStateOf(CvssPrivilegesRequired.NONE) }
    var ui by remember { mutableStateOf(CvssUserInteraction.NONE) }
    var scope by remember { mutableStateOf(CvssScope.UNCHANGED) }
    var c by remember { mutableStateOf(CvssImpact.HIGH) }
    var i by remember { mutableStateOf(CvssImpact.HIGH) }
    var a by remember { mutableStateOf(CvssImpact.NONE) }

    val result = remember(av, ac, pr, ui, scope, c, i, a) {
        CvssCalculator.calculate(av, ac, pr, ui, scope, c, i, a)
    }

    val severityColor = when (result.severity) {
        CvssSeverity.CRITICAL, CvssSeverity.HIGH -> MaterialTheme.colorScheme.error
        CvssSeverity.MEDIUM -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cyberColors.surfaceElevated,
                border = BorderStroke(1.dp, severityColor.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = String.format(Locale.US, "%.1f", result.score),
                            style = MaterialTheme.typography.headlineLarge,
                            color = severityColor,
                            modifier = Modifier.testTag("cvss_score_value")
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = severityColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (isArabic) result.severity.labelAr else result.severity.labelEn,
                                style = MaterialTheme.typography.titleMedium,
                                color = severityColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = result.vector,
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = cyberColors.textMuted
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val prompt = if (isArabic) {
                                "اشرح لي معنى متجه CVSS التالي (${result.vector}) بدرجة ${result.score} وما أولويات المعالجة الدفاعية."
                            } else {
                                "Explain this CVSS v3.1 vector (${result.vector}, score ${result.score}) and prioritize defensive mitigations."
                            }
                            onAskAiWithPrompt(prompt)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.ask_ai_explain_cvss))
                    }
                }
            }
        }

        item {
            MetricSelectorCard("Attack Vector (AV)", CvssAttackVector.entries, av, { av = it }) { it.label }
        }
        item {
            MetricSelectorCard("Attack Complexity (AC)", CvssAttackComplexity.entries, ac, { ac = it }) { it.label }
        }
        item {
            MetricSelectorCard("Privileges Required (PR)", CvssPrivilegesRequired.entries, pr, { pr = it }) { it.label }
        }
        item {
            MetricSelectorCard("User Interaction (UI)", CvssUserInteraction.entries, ui, { ui = it }) { it.label }
        }
        item {
            MetricSelectorCard("Scope (S)", CvssScope.entries, scope, { scope = it }) { it.label }
        }
        item {
            MetricSelectorCard("Confidentiality (C)", CvssImpact.entries, c, { c = it }) { it.label }
        }
        item {
            MetricSelectorCard("Integrity (I)", CvssImpact.entries, i, { i = it }) { it.label }
        }
        item {
            MetricSelectorCard("Availability (A)", CvssImpact.entries, a, { a = it }) { it.label }
        }
    }
}

@Composable
private fun <T> MetricSelectorCard(
    title: String,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    labelOf: (T) -> String
) {
    val cyberColors = LocalCyberColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, cyberColors.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { option ->
                    FilterChip(
                        selected = option == selected,
                        onClick = { onSelect(option) },
                        label = { Text(labelOf(option)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun HeadersAndEntropyTab(
    isArabic: Boolean,
    onAskAiWithPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cyberColors = LocalCyberColors.current
    var rawHeaders by remember { mutableStateOf("") }
    var testPhrase by remember { mutableStateOf("") }
    val findings = remember(rawHeaders) { HeaderAndEntropyAnalyzer.analyzeHeaders(rawHeaders) }
    val entropy = remember(testPhrase) { HeaderAndEntropyAnalyzer.estimatePasswordEntropyBits(testPhrase) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cyberColors.surfaceElevated,
                border = BorderStroke(1.dp, cyberColors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.headers_audit_heading),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    OutlinedTextField(
                        value = rawHeaders,
                        onValueChange = { rawHeaders = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("headers_input"),
                        minLines = 4,
                        maxLines = 8,
                        placeholder = {
                            Text("Strict-Transport-Security: max-age=31536000\nX-Content-Type-Options: nosniff")
                        },
                        trailingIcon = {
                            if (rawHeaders.isNotEmpty()) {
                                IconButton(onClick = { rawHeaders = "" }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.clear),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    )
                    if (findings.isNotEmpty()) {
                        findings.forEach { item ->
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    imageVector = if (item.isPass) Icons.Outlined.CheckCircle else Icons.Outlined.Warning,
                                    contentDescription = null,
                                    tint = if (item.isPass) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = item.header,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = item.status,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cyberColors.textMuted
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = {
                                val prompt = if (isArabic) {
                                    "ساعدني في تحسين ترويسات أمان HTTP التالية واقترح سياسة CSP آمنة:\n```\n$rawHeaders\n```"
                                } else {
                                    "Help me harden these HTTP response headers and design a strict CSP:\n```\n$rawHeaders\n```"
                                }
                                onAskAiWithPrompt(prompt)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.ask_ai_harden_headers))
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cyberColors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Construction, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.entropy_heading),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = stringResource(R.string.entropy_local_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = cyberColors.textMuted
                    )
                    OutlinedTextField(
                        value = testPhrase,
                        onValueChange = { testPhrase = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.entropy_placeholder)) }
                    )
                    if (testPhrase.isNotEmpty()) {
                        Text(
                            text = String.format(Locale.US, "%.1f bits • %s", entropy.first, entropy.second),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CodecAndHashTab(
    modifier: Modifier = Modifier
) {
    val cyberColors = LocalCyberColors.current
    var inputText by remember { mutableStateOf("") }
    var hmacKey by remember { mutableStateOf("") }
    var codecOutput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cyberColors.surfaceElevated,
                border = BorderStroke(1.dp, cyberColors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.codec_hash_heading),
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("codec_input"),
                        minLines = 3,
                        maxLines = 6,
                        placeholder = { Text(stringResource(R.string.codec_input_placeholder)) },
                        trailingIcon = {
                            if (inputText.isNotEmpty()) {
                                IconButton(onClick = {
                                    inputText = ""
                                    codecOutput = ""
                                }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.clear),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { codecOutput = CryptoAndCodecTools.encodeBase64(inputText) },
                            modifier = Modifier.height(48.dp)
                        ) { Text("Base64 Encode") }
                        OutlinedButton(
                            onClick = {
                                codecOutput = CryptoAndCodecTools.decodeBase64(inputText)
                                    .getOrElse { "Invalid Base64: ${it.message}" }
                            },
                            modifier = Modifier.height(48.dp)
                        ) { Text("Base64 Decode") }
                        OutlinedButton(
                            onClick = { codecOutput = CryptoAndCodecTools.encodeUrl(inputText) },
                            modifier = Modifier.height(48.dp)
                        ) { Text("URL Encode") }
                        OutlinedButton(
                            onClick = {
                                codecOutput = CryptoAndCodecTools.decodeUrl(inputText)
                                    .getOrElse { "Invalid URL: ${it.message}" }
                            },
                            modifier = Modifier.height(48.dp)
                        ) { Text("URL Decode") }
                        OutlinedButton(
                            onClick = { codecOutput = CryptoAndCodecTools.encodeHex(inputText) },
                            modifier = Modifier.height(48.dp)
                        ) { Text("Hex Encode") }
                        OutlinedButton(
                            onClick = {
                                codecOutput = CryptoAndCodecTools.decodeHex(inputText)
                                    .getOrElse { "Invalid Hex: ${it.message}" }
                            },
                            modifier = Modifier.height(48.dp)
                        ) { Text("Hex Decode") }
                    }
                    if (codecOutput.isNotEmpty()) {
                        CodeBlockCard(language = "output", code = codecOutput)
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cyberColors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.hash_hmac_heading),
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedTextField(
                        value = hmacKey,
                        onValueChange = { hmacKey = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.hmac_key_placeholder)) }
                    )
                    if (inputText.isNotEmpty()) {
                        val sha256 = remember(inputText) { CryptoAndCodecTools.sha256Hex(inputText) }
                        val sha512 = remember(inputText) { CryptoAndCodecTools.sha512Hex(inputText) }
                        CodeBlockCard(language = "sha-256", code = sha256)
                        CodeBlockCard(language = "sha-512", code = sha512)
                        if (hmacKey.isNotEmpty()) {
                            val hmac = remember(inputText, hmacKey) {
                                CryptoAndCodecTools.hmacSha256Hex(inputText, hmacKey)
                            }
                            CodeBlockCard(language = "hmac-sha256", code = hmac)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CspAndScannerTab(
    isArabic: Boolean,
    onAskAiWithPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cyberColors = LocalCyberColors.current
    var blockInlineScripts by remember { mutableStateOf(true) }
    var blockFraming by remember { mutableStateOf(true) }
    var blockObjectEmbed by remember { mutableStateOf(true) }
    var upgradeHttps by remember { mutableStateOf(true) }
    var scanSnippet by remember { mutableStateOf("") }

    val cspHeader = remember(blockInlineScripts, blockFraming, blockObjectEmbed, upgradeHttps) {
        CspPolicyBuilder.build(
            blockInlineScripts = blockInlineScripts,
            blockFraming = blockFraming,
            blockObjectEmbed = blockObjectEmbed,
            upgradeInsecureRequests = upgradeHttps
        )
    }
    val scanResult = remember(scanSnippet) { SecretRedactor.redact(scanSnippet) }

    LazyColumn(
        modifier = modifier.testTag("csp_scanner_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = cyberColors.surfaceElevated,
                border = BorderStroke(1.dp, cyberColors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.csp_builder_heading),
                        style = MaterialTheme.typography.titleMedium
                    )
                    PolicyToggleRow(
                        label = stringResource(R.string.csp_block_inline_scripts),
                        checked = blockInlineScripts,
                        onCheckedChange = { blockInlineScripts = it }
                    )
                    PolicyToggleRow(
                        label = stringResource(R.string.csp_block_framing),
                        checked = blockFraming,
                        onCheckedChange = { blockFraming = it }
                    )
                    PolicyToggleRow(
                        label = stringResource(R.string.csp_block_objects),
                        checked = blockObjectEmbed,
                        onCheckedChange = { blockObjectEmbed = it }
                    )
                    PolicyToggleRow(
                        label = stringResource(R.string.csp_upgrade_https),
                        checked = upgradeHttps,
                        onCheckedChange = { upgradeHttps = it }
                    )
                    CodeBlockCard(language = "http", code = cspHeader)
                    Button(
                        onClick = {
                            val prompt = if (isArabic) {
                                "راجع سياسة Content-Security-Policy التالية واقترح أي تحسينات إضافية لإنتاج آمن:\n```http\n$cspHeader\n```"
                            } else {
                                "Audit this Content-Security-Policy header and suggest any hardening refinements for production:\n```http\n$cspHeader\n```"
                            }
                            onAskAiWithPrompt(prompt)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.ask_ai_audit_csp))
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, cyberColors.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.secret_scanner_heading),
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedTextField(
                        value = scanSnippet,
                        onValueChange = { scanSnippet = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("secret_scanner_input"),
                        minLines = 3,
                        maxLines = 6,
                        placeholder = { Text(stringResource(R.string.secret_scanner_placeholder)) },
                        trailingIcon = {
                            if (scanSnippet.isNotEmpty()) {
                                IconButton(onClick = { scanSnippet = "" }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.clear),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    )
                    if (scanSnippet.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.secret_scanner_count, scanResult.redactedCount),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (scanResult.redactedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                        if (scanResult.redactedCount > 0) {
                            CodeBlockCard(language = "redacted", code = scanResult.sanitizedText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PolicyToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
