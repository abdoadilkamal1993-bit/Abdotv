package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Paid
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.MonetizationConfig
import com.example.data.WithdrawalMethod
import com.example.data.WithdrawalRequest
import com.example.data.WithdrawalStatus
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.formatUsd
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldSuccess

@Composable
fun AdminMonetizationSettingsCard(
    config: MonetizationConfig,
    busy: Boolean,
    onSaveConfig: (MonetizationConfig) -> Unit,
) {
    var videoPoints by remember { mutableStateOf(config.rewardPerVideoPoints.toString()) }
    var videoUsd by remember { mutableStateOf(config.rewardPerVideoUsd.toString()) }
    var adPoints by remember { mutableStateOf(config.rewardPerAdPoints.toString()) }
    var adUsd by remember { mutableStateOf(config.rewardPerAdUsd.toString()) }
    var preRollSec by remember { mutableStateOf(config.preRollDurationSeconds.toString()) }
    var preRollMandatory by remember { mutableStateOf(config.preRollMandatory) }
    var minWithdrawal by remember { mutableStateOf(config.minWithdrawalUsd.toString()) }
    var adsensePubId by remember { mutableStateOf(config.adsensePublisherId) }
    var adsenseBannerCode by remember { mutableStateOf(config.adsenseBannerCode) }
    var adsterraBannerCode by remember { mutableStateOf(config.adsterraBannerCode) }
    var adsterraPrerollCode by remember { mutableStateOf(config.adsterraPrerollCode) }

    LaunchedEffect(config) {
        videoPoints = config.rewardPerVideoPoints.toString()
        videoUsd = config.rewardPerVideoUsd.toString()
        adPoints = config.rewardPerAdPoints.toString()
        adUsd = config.rewardPerAdUsd.toString()
        preRollSec = config.preRollDurationSeconds.toString()
        preRollMandatory = config.preRollMandatory
        minWithdrawal = config.minWithdrawalUsd.toString()
        adsensePubId = config.adsensePublisherId
        adsenseBannerCode = config.adsenseBannerCode
        adsterraBannerCode = config.adsterraBannerCode
        adsterraPrerollCode = config.adsterraPrerollCode
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "إعدادات الأرباح والمكافآت",
                style = MaterialTheme.typography.titleMedium,
                color = AmberGold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = videoPoints,
                    onValueChange = { videoPoints = it },
                    label = { Text("نقاط لكل فيديو") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("admin_video_points_input"),
                )
                OutlinedTextField(
                    value = videoUsd,
                    onValueChange = { videoUsd = it },
                    label = { Text("ربح الفيديو ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = adPoints,
                    onValueChange = { adPoints = it },
                    label = { Text("نقاط لكل إعلان") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = adUsd,
                    onValueChange = { adUsd = it },
                    label = { Text("ربح الإعلان ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = preRollSec,
                    onValueChange = { preRollSec = it },
                    label = { Text("مدة إعلان قبل الفيديو (ث)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = minWithdrawal,
                    onValueChange = { minWithdrawal = it },
                    label = { Text("الحد الأدنى للسحب ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("تفعيل إعلان 15ث الإجباري قبل الفيديو", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = preRollMandatory,
                    onCheckedChange = { preRollMandatory = it },
                    modifier = Modifier.testTag("admin_preroll_switch"),
                )
            }

            Text(
                text = "أكواد شبكات الإعلانات (AdSense / Adsterra)",
                style = MaterialTheme.typography.titleMedium,
                color = CyanAccent,
            )
            OutlinedTextField(
                value = adsensePubId,
                onValueChange = { adsensePubId = it },
                label = { Text("AdSense Publisher ID (مثال: ca-pub-...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_adsense_pub_input"),
            )
            OutlinedTextField(
                value = adsenseBannerCode,
                onValueChange = { adsenseBannerCode = it },
                label = { Text("كود بانر Google AdSense") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = adsterraBannerCode,
                onValueChange = { adsterraBannerCode = it },
                label = { Text("كود بانر Adsterra") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = adsterraPrerollCode,
                onValueChange = { adsterraPrerollCode = it },
                label = { Text("كود فيديو Adsterra قبل التشغيل") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "تُحفظ أكواد الشبكات الإعلانية بأمان في قاعدة البيانات دون تنفيذ سكربتات خارجية غير موثوقة داخل التطبيق.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(
                enabled = !busy,
                onClick = {
                    onSaveConfig(
                        MonetizationConfig(
                            rewardPerVideoPoints = videoPoints.toLongOrNull() ?: 35L,
                            rewardPerVideoUsd = videoUsd.toDoubleOrNull() ?: 0.04,
                            rewardPerAdPoints = adPoints.toLongOrNull() ?: 75L,
                            rewardPerAdUsd = adUsd.toDoubleOrNull() ?: 0.08,
                            preRollDurationSeconds = preRollSec.toLongOrNull() ?: 15L,
                            preRollMandatory = preRollMandatory,
                            minWithdrawalUsd = minWithdrawal.toDoubleOrNull() ?: 1.0,
                            adsensePublisherId = adsensePubId,
                            adsenseBannerCode = adsenseBannerCode,
                            adsterraBannerCode = adsterraBannerCode,
                            adsterraPrerollCode = adsterraPrerollCode,
                        )
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color(0xFF1F1600)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("admin_save_monetization_button"),
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (busy) "جاري الحفظ..." else "حفظ إعدادات الأرباح والأكواد")
            }
        }
    }
}

@Composable
fun AdminWithdrawalCard(
    request: WithdrawalRequest,
    busy: Boolean,
    onReview: (WithdrawalRequest, WithdrawalStatus, String) -> Unit,
) {
    val statusEnum = WithdrawalStatus.fromKey(request.status)
    val badgeColor = when (statusEnum) {
        WithdrawalStatus.PAID -> EmeraldSuccess
        WithdrawalStatus.APPROVED -> CyanAccent
        WithdrawalStatus.REJECTED -> MaterialTheme.colorScheme.error
        WithdrawalStatus.PENDING -> AmberGold
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${request.userName} • ${formatUsd(request.amountUsd)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        "${WithdrawalMethod.fromKey(request.method).labelAr} • ${request.destination}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(color = badgeColor.copy(alpha = 0.16f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = statusEnum.labelAr,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            if (statusEnum == WithdrawalStatus.PENDING || statusEnum == WithdrawalStatus.APPROVED) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (statusEnum == WithdrawalStatus.PENDING) {
                        OutlinedButton(
                            onClick = { onReview(request, WithdrawalStatus.APPROVED, "قيد التنفيذ") },
                            enabled = !busy,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("admin_approve_wd_${request.id}"),
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("موافقة", maxLines = 1)
                        }
                    }
                    Button(
                        onClick = { onReview(request, WithdrawalStatus.PAID, "تم التحويل بنجاح") },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = Color(0xFF002418)),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_paid_wd_${request.id}"),
                    ) {
                        Icon(Icons.Rounded.Paid, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تم الدفع", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onReview(request, WithdrawalStatus.REJECTED, "تم الرفض واسترجاع الرصيد") },
                        enabled = !busy,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier.height(48.dp).testTag("admin_reject_wd_${request.id}"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "رفض", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun AdminWithdrawalsEmptyState() {
    EmptyStatePanel(
        icon = Icons.Rounded.AccountBalanceWallet,
        title = "لا توجد طلبات سحب حالياً",
        description = "عندما يطلب المستخدمون سحب أرباحهم ستظهر الطلبات هنا للمراجعة والتحويل.",
    )
}
