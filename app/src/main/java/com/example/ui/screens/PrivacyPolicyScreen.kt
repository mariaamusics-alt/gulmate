package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MatrimonyBurgundy
import com.example.ui.theme.VerifiedGreen

const val GULMATE_WEBSITE_URL = "https://gulmate.com"
const val GULMATE_CONTACT_EMAIL = "gulmatecom@gmail.com"
const val PRIVACY_POLICY_LAST_UPDATED = "Last Updated: December 2026"

val PRIVACY_POLICY_FULL_TEXT_CONTENT = """
Privacy Policy – Gulmate
$PRIVACY_POLICY_LAST_UPDATED
Website: $GULMATE_WEBSITE_URL
Contact Email: $GULMATE_CONTACT_EMAIL

1. Introduction & Eligibility (18+ Only)
Gulmate ("we", "our", "us"), accessible via the Gulmate mobile application and $GULMATE_WEBSITE_URL, is a matrimony platform designed to help adults find life partners ("Find Your Soulmate"). By using Gulmate, you confirm that you are at least 18 years of age (and of legal marriageable age under applicable Indian laws). We strictly prohibit minors from creating accounts.

2. Information We Collect
- Account & Profile Details: Name, date of birth, gender, phone number, email address, location, photographs, education, profession, family background, and partner preferences (including optional community, religion, or lifestyle details you choose to share).
- Identity & Selfie Verification: To prevent fake profiles and ensure community safety, we may request a live selfie for automated verification. Verification data is used strictly for identity confirmation and fraud prevention.
- Technical & Security Data: Device information, app crash logs, and security tokens (via Google Firebase and Google Play Integrity) to protect the platform from bots and unauthorized access.

3. How We Use Your Information
- To create and manage your matrimony profile and suggest compatible matches.
- To verify user authenticity, prevent fraud, and maintain a safe matchmaking environment.
- To enable communication features and respond to your support requests.
- To comply with legal obligations under Indian law.

4. Data Storage, Security & Sharing
- Your data is securely stored using encrypted cloud infrastructure (Google Firebase).
- We never sell your personal data to third-party advertisers or data brokers.
- Profile details you mark as public are visible only to registered Gulmate users for matchmaking purposes.
- We may disclose information only if required by law enforcement or a valid legal order under Indian law.

5. Your Rights Under Indian Law (DPDP Act, 2023)
As a Data Principal, you have the right to:
- Access & Correction: View and edit your profile information anytime within the app.
- Withdraw Consent: Withdraw your consent for data processing at any time.
- Account & Data Deletion (Right to Erasure): Permanently delete your account and associated personal data directly from the app settings or by emailing $GULMATE_CONTACT_EMAIL. Requests are processed within 7–15 business days.

6. Child Safety & Zero Tolerance Policy
Gulmate maintains a strict zero-tolerance policy against Child Sexual Abuse and Exploitation (CSAE), harassment, impersonation, and fraudulent behavior. Any violation results in immediate account termination and reporting to relevant authorities.

7. Grievance Redressal (Grievance Officer – India)
In accordance with the Information Technology Act, 2000 and the Digital Personal Data Protection Act, 2023, if you have any privacy concerns, complaints, or data deletion requests, please contact our Grievance Officer:
- Designation: Grievance Officer, Gulmate
- Email: $GULMATE_CONTACT_EMAIL
- Website: $GULMATE_WEBSITE_URL
- Response Time: We acknowledge complaints within 24–48 hours and aim to resolve them within 15 days.
""".trimIndent()

private fun openEmailClient(context: Context, email: String, subject: String) {
    val mailtoUri = Uri.parse("mailto:$email?subject=${Uri.encode(subject)}")
    val intent = Intent(Intent.ACTION_SENDTO, mailtoUri)
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "Contact us at $email", Toast.LENGTH_LONG).show()
    }
}

private fun openWebsiteUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "Visit $url in your browser", Toast.LENGTH_LONG).show()
    }
}

private fun copyPolicyToClipboard(context: Context) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText("Gulmate Privacy Policy", PRIVACY_POLICY_FULL_TEXT_CONTENT)
    clipboard.setPrimaryClip(clip)
    Toast.makeText(context, "Privacy Policy copied to clipboard", Toast.LENGTH_SHORT).show()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    BackHandler(enabled = true) {
        onBack()
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("privacy_policy_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Privacy Policy – Gulmate",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = PRIVACY_POLICY_LAST_UPDATED,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("privacy_policy_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { copyPolicyToClipboard(context) },
                        modifier = Modifier.testTag("privacy_policy_copy_top_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copy Privacy Policy",
                            tint = MatrimonyBurgundy
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 700.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header Banner
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(MatrimonyBurgundy, Color(0xFF560A24))
                                    )
                                )
                                .padding(20.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = CircleShape,
                                        color = GoldAccent.copy(alpha = 0.2f),
                                        border = BorderStroke(1.dp, GoldAccent.copy(alpha = 0.7f)),
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Shield,
                                                contentDescription = null,
                                                tint = GoldAccent,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Privacy Policy – Gulmate",
                                            color = Color.White,
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = "$PRIVACY_POLICY_LAST_UPDATED • DPDP Act 2023 & IT Act 2000",
                                            color = GoldAccent,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }

                                HorizontalDivider(color = Color.White.copy(alpha = 0.16f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clickable { openWebsiteUrl(context, GULMATE_WEBSITE_URL) }
                                            .testTag("privacy_policy_website_chip")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Language,
                                                contentDescription = "Website",
                                                tint = GoldAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = GULMATE_WEBSITE_URL,
                                                color = Color.White,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                textDecoration = TextDecoration.Underline
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.White.copy(alpha = 0.14f),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clickable {
                                                openEmailClient(
                                                    context,
                                                    GULMATE_CONTACT_EMAIL,
                                                    "Gulmate Privacy Inquiry"
                                                )
                                            }
                                            .testTag("privacy_policy_email_chip")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Email,
                                                contentDescription = "Email",
                                                tint = GoldAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = GULMATE_CONTACT_EMAIL,
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                textDecoration = TextDecoration.Underline
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 1. Introduction & Eligibility (18+ Only)
                item {
                    PolicySectionCard(
                        number = "1",
                        title = "Introduction & Eligibility (18+ Only)",
                        icon = Icons.Default.VerifiedUser
                    ) {
                        Text(
                            text = "Gulmate (\"we\", \"our\", \"us\"), accessible via the Gulmate mobile application and $GULMATE_WEBSITE_URL, is a matrimony platform designed to help adults find life partners (\"Find Your Soulmate\"). By using Gulmate, you confirm that you are at least 18 years of age (and of legal marriageable age under applicable Indian laws). We strictly prohibit minors from creating accounts.",
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 21.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // 2. Information We Collect
                item {
                    PolicySectionCard(
                        number = "2",
                        title = "Information We Collect",
                        icon = Icons.Default.PrivacyTip
                    ) {
                        PolicyBullet(
                            label = "Account & Profile Details:",
                            body = "Name, date of birth, gender, phone number, email address, location, photographs, education, profession, family background, and partner preferences (including optional community, religion, or lifestyle details you choose to share)."
                        )
                        PolicyBullet(
                            label = "Identity & Selfie Verification:",
                            body = "To prevent fake profiles and ensure community safety, we may request a live selfie for automated verification. Verification data is used strictly for identity confirmation and fraud prevention."
                        )
                        PolicyBullet(
                            label = "Technical & Security Data:",
                            body = "Device information, app crash logs, and security tokens (via Google Firebase and Google Play Integrity) to protect the platform from bots and unauthorized access."
                        )
                    }
                }

                // 3. How We Use Your Information
                item {
                    PolicySectionCard(
                        number = "3",
                        title = "How We Use Your Information",
                        icon = Icons.Default.CheckCircle
                    ) {
                        PolicyBullet(body = "To create and manage your matrimony profile and suggest compatible matches.")
                        PolicyBullet(body = "To verify user authenticity, prevent fraud, and maintain a safe matchmaking environment.")
                        PolicyBullet(body = "To enable communication features and respond to your support requests.")
                        PolicyBullet(body = "To comply with legal obligations under Indian law.")
                    }
                }

                // 4. Data Storage, Security & Sharing
                item {
                    PolicySectionCard(
                        number = "4",
                        title = "Data Storage, Security & Sharing",
                        icon = Icons.Default.Lock
                    ) {
                        PolicyBullet(body = "Your data is securely stored using encrypted cloud infrastructure (Google Firebase).")
                        PolicyBullet(
                            label = "We never sell",
                            body = "your personal data to third-party advertisers or data brokers."
                        )
                        PolicyBullet(body = "Profile details you mark as public are visible only to registered Gulmate users for matchmaking purposes.")
                        PolicyBullet(body = "We may disclose information only if required by law enforcement or a valid legal order under Indian law.")
                    }
                }

                // 5. Your Rights Under Indian Law (DPDP Act, 2023)
                item {
                    PolicySectionCard(
                        number = "5",
                        title = "Your Rights Under Indian Law (DPDP Act, 2023)",
                        icon = Icons.Default.Gavel
                    ) {
                        Text(
                            text = "As a Data Principal, you have the right to:",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        PolicyBullet(
                            label = "Access & Correction:",
                            body = "View and edit your profile information anytime within the app."
                        )
                        PolicyBullet(
                            label = "Withdraw Consent:",
                            body = "Withdraw your consent for data processing at any time."
                        )
                        PolicyBullet(
                            label = "Account & Data Deletion (Right to Erasure):",
                            body = "Permanently delete your account and associated personal data directly from the app settings or by emailing $GULMATE_CONTACT_EMAIL. Requests are processed within 7–15 business days."
                        )
                    }
                }

                // 6. Child Safety & Zero Tolerance Policy
                item {
                    PolicySectionCard(
                        number = "6",
                        title = "Child Safety & Zero Tolerance Policy",
                        icon = Icons.Default.Security,
                        accentColor = Color(0xFFC62828)
                    ) {
                        Text(
                            text = "Gulmate maintains a strict zero-tolerance policy against Child Sexual Abuse and Exploitation (CSAE), harassment, impersonation, and fraudulent behavior. Any violation results in immediate account termination and reporting to relevant authorities.",
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 21.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // 7. Grievance Redressal (Grievance Officer – India)
                item {
                    PolicySectionCard(
                        number = "7",
                        title = "Grievance Redressal (Grievance Officer – India)",
                        icon = Icons.Default.Email,
                        accentColor = VerifiedGreen
                    ) {
                        Text(
                            text = "In accordance with the Information Technology Act, 2000 and the Digital Personal Data Protection Act, 2023, if you have any privacy concerns, complaints, or data deletion requests, please contact our Grievance Officer:",
                            style = MaterialTheme.typography.bodyMedium,
                            lineHeight = 21.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GrievanceInfoRow("Designation", "Grievance Officer, Gulmate")
                                GrievanceInfoRow(
                                    label = "Email",
                                    value = GULMATE_CONTACT_EMAIL,
                                    isLink = true,
                                    onClick = {
                                        openEmailClient(
                                            context,
                                            GULMATE_CONTACT_EMAIL,
                                            "Grievance / Privacy Request - Gulmate"
                                        )
                                    }
                                )
                                GrievanceInfoRow(
                                    label = "Website",
                                    value = GULMATE_WEBSITE_URL,
                                    isLink = true,
                                    onClick = { openWebsiteUrl(context, GULMATE_WEBSITE_URL) }
                                )
                                GrievanceInfoRow(
                                    label = "Response Time",
                                    value = "We acknowledge complaints within 24–48 hours and aim to resolve them within 15 days."
                                )
                            }
                        }
                    }
                }

                // Bottom Actions Footer
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onBack,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("privacy_policy_accept_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MatrimonyBurgundy)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "I Understand & Close",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }

                        OutlinedButton(
                            onClick = { copyPolicyToClipboard(context) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("privacy_policy_copy_bottom_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MatrimonyBurgundy.copy(alpha = 0.4f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                tint = MatrimonyBurgundy,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Copy Full Privacy Policy",
                                fontWeight = FontWeight.SemiBold,
                                color = MatrimonyBurgundy
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PolicySectionCard(
    number: String,
    title: String,
    icon: ImageVector,
    accentColor: Color = MatrimonyBurgundy,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(accentColor.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "$number. $title",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            content()
        }
    }
}

@Composable
private fun PolicyBullet(
    label: String? = null,
    body: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "•",
            color = MatrimonyBurgundy,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(
            text = buildAnnotatedString {
                if (!label.isNullOrBlank()) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                        append("$label ")
                    }
                }
                append(body)
            },
            style = MaterialTheme.typography.bodyMedium,
            lineHeight = 21.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun GrievanceInfoRow(
    label: String,
    value: String,
    isLink: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val rowModifier = if (onClick != null) {
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 36.dp)
            .clickable { onClick() }
    } else {
        Modifier.fillMaxWidth()
    }
    Column(modifier = rowModifier) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MatrimonyBurgundy
        )
        Text(
            text = value,
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            fontWeight = if (isLink) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isLink) MatrimonyBurgundy else MaterialTheme.colorScheme.onSurface,
            textDecoration = if (isLink) TextDecoration.Underline else TextDecoration.None
        )
    }
}
