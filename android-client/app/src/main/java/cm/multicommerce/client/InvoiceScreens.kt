package cm.multicommerce.client

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * VF-6 — Rendu à l'écran des modèles de facture.
 *
 * La facture est présentée comme une feuille de papier (fond blanc,
 * couleurs de l'apparence en mode clair) : le document reste lisible
 * et imprimable dans les deux thèmes, et l'écran montre exactement ce
 * que le PDF partagé contient. Aucun montant n'est recalculé : tout
 * vient du [InvoiceDoc] composé par [InvoiceDocument].
 */
@Composable
fun InvoiceDocumentView(doc: InvoiceDoc, template: InvoiceTemplate, appearance: Int, modifier: Modifier = Modifier) {
    val palette = opalinePalette(appearance, false)
    val effectiveTemplate=doc.templateName.takeIf {it.isNotBlank()}?.let {InvoiceTemplate.fromName(it)} ?: template
    when (effectiveTemplate) {
        InvoiceTemplate.CLASSIQUE -> ClassicInvoiceView(doc, palette, modifier)
        InvoiceTemplate.COLOREE -> ColoreeInvoiceView(doc, palette, modifier)
        InvoiceTemplate.TICKET -> TicketInvoiceView(doc, palette, modifier)
        InvoiceTemplate.ELEGANTE -> EleganteInvoiceView(doc, palette, modifier)
        InvoiceTemplate.MODERNE -> ModerneInvoiceView(doc, palette, modifier)
        InvoiceTemplate.BOUTIQUE -> BoutiqueInvoiceView(doc, palette, modifier)
    }
}

/**
 * Emblème d'en-tête : le logo de la boutique dans un cercle ; à défaut,
 * les initiales de la boutique ; à défaut encore, l'icône du métier.
 * Jamais un trou vide.
 */
@Composable
fun InvoiceEmblem(shop: InvoiceShop, size: Dp, ring: Color, fallbackBackground: Color, contentColor: Color, modifier: Modifier = Modifier) {
    val bitmap = rememberPhotoBitmap(shop.logoPath)
    Box(
        modifier.size(size).clip(CircleShape)
            .background(if (bitmap == null) fallbackBackground else Color.Transparent)
            .border(2.dp, ring, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        when {
            bitmap != null -> Image(bitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            shop.initials().isNotBlank() -> Text(shop.initials(), color = contentColor, fontSize = (size.value * 0.36f).sp, fontWeight = FontWeight.Bold)
            else -> Icon(
                painterResource(sectorIcons[shop.sector.coerceIn(sectorIcons.indices)]),
                contentDescription = null, tint = contentColor, modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}

@Composable
private fun DashedDivider(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(1.dp)) {
        drawLine(
            color = color, start = Offset(0f, 0f), end = Offset(size.width, 0f),
            strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
        )
    }
}

@Composable
private fun InvoiceLegalLine(doc: InvoiceDoc, palette: OpalinePalette) {
    Text(
        "${doc.legalMention} · Document d'origine conservé par la boutique.",
        color = palette.muted, fontSize = 8.5.sp, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

// ---------- Modèle Classique ----------

@Composable
private fun ClassicInvoiceView(doc: InvoiceDoc, palette: OpalinePalette, modifier: Modifier) {
    Column(
        modifier.background(Color.White, RoundedCornerShape(16.dp))
            .border(1.dp, palette.line, RoundedCornerShape(16.dp))
    ) {
        Row(
            Modifier.fillMaxWidth()
                .background(palette.hero, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InvoiceEmblem(doc.shop, 44.dp, Color.White, palette.accent, Color.White)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(doc.shop.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                doc.shop.contactLine().takeIf { it.isNotBlank() }?.let {
                    Text(it, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column {
                    Text(androidx.compose.ui.res.stringResource(R.string.ui_7a0aa1554ac7), color = palette.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(doc.number, color = palette.muted, fontSize = 11.sp)
                }
                Spacer(Modifier.weight(1f))
                Text("Date : ${doc.dateLong}", color = palette.muted, fontSize = 11.sp)
            }
            doc.customerName?.let {
                Spacer(Modifier.height(10.dp))
                Text(androidx.compose.ui.res.stringResource(R.string.ui_50d7026e31bc), color = palette.muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text(it, color = palette.ink, fontSize = 12.sp)
            }
            doc.sellerName?.let {
                Spacer(Modifier.height(6.dp))
                Text("Vendeur : $it", color = palette.muted, fontSize = 10.5.sp)
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().background(palette.soft, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_29d94922512b), Modifier.weight(1f), color = palette.ink, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text(androidx.compose.ui.res.stringResource(R.string.ui_a258a8ef030a), Modifier.width(56.dp), color = palette.ink, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(androidx.compose.ui.res.stringResource(R.string.ui_60c1e34b3db1), Modifier.width(78.dp), color = palette.ink, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                Text(androidx.compose.ui.res.stringResource(R.string.ui_947cc07e2b3e), Modifier.width(74.dp), color = palette.ink, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
            }
            doc.lines.forEach { line ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(line.name, Modifier.weight(1f), color = palette.ink, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${line.qty} ${line.unit}", Modifier.width(56.dp), color = palette.ink, fontSize = 11.sp, textAlign = TextAlign.Center)
                    Text(line.unitPriceLabel {moneyNumber(it)}, Modifier.width(78.dp), color = palette.ink, fontSize = 11.sp, textAlign = TextAlign.End)
                    Text(moneyNumber(line.amount), Modifier.width(74.dp), color = palette.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
            }
            if (doc.lines.any { it.negotiated }) {
                Spacer(Modifier.height(4.dp))
                Text(androidx.compose.ui.res.stringResource(R.string.ui_486dcaa50b26), color = palette.muted, fontSize = 9.sp)
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                Column(
                    Modifier.widthIn(min = 230.dp, max = 290.dp)
                        .border(1.dp, palette.line, RoundedCornerShape(8.dp)).padding(12.dp)
                ) {
                    doc.paymentRows().forEach { row ->
                        val strong = row.kind == InvoiceRowKind.TOTAL || row.kind == InvoiceRowKind.DUE
                        val color = if (row.kind == InvoiceRowKind.TOTAL) palette.hero else palette.ink
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(row.label, color = color, fontSize = 12.sp, fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal)
                            Text(doc.money(row.amount), color = color, fontSize = 12.sp, fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal)
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
            if (doc.settled && doc.paid > 0L) {
                Spacer(Modifier.height(12.dp))
                Text(androidx.compose.ui.res.stringResource(R.string.ui_a76f5d8f4856), Modifier.fillMaxWidth(), color = palette.hero, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(10.dp))
            Text(doc.thanks, Modifier.fillMaxWidth(), color = palette.ink, fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            InvoiceLegalLine(doc, palette)
        }
    }
}

// ---------- Modèle Colorée ----------

@Composable
private fun ColoreeInvoiceView(doc: InvoiceDoc, palette: OpalinePalette, modifier: Modifier) {
    val tints = listOf(
        palette.soft,
        opalineMix(palette.soft, palette.active, 0.45f),
        opalineMix(palette.soft, palette.hero, 0.20f)
    )
    Column(
        modifier.background(Color.White, RoundedCornerShape(16.dp))
            .border(1.dp, palette.line, RoundedCornerShape(16.dp))
    ) {
        Row(
            Modifier.fillMaxWidth()
                .background(
                    Brush.horizontalGradient(listOf(palette.hero, palette.accent)),
                    RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                )
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InvoiceEmblem(doc.shop, 46.dp, Color.White, palette.accent, Color.White)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(doc.shop.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                doc.shop.contactLine().takeIf { it.isNotBlank() }?.let {
                    Text(it, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_7ba96f08a0bf), color = palette.accent, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text("FACTURE N° : ${doc.number}", color = palette.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("Date : ${doc.dateLong}", color = palette.ink, fontSize = 10.5.sp)
                    doc.customerName?.let { Text("Client : $it", color = palette.ink, fontSize = 10.5.sp) }
                    doc.sellerName?.let { Text("Vendeur : $it", color = palette.muted, fontSize = 10.5.sp) }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(androidx.compose.ui.res.stringResource(R.string.ui_21588356404d), Modifier.fillMaxWidth(), color = palette.accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, letterSpacing = 2.sp)
            Spacer(Modifier.height(6.dp))
            DashedDivider(palette.line)
            Spacer(Modifier.height(10.dp))
            doc.lines.forEachIndexed { index, line ->
                Row(
                    Modifier.fillMaxWidth().background(tints[index % tints.size], RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(line.name, color = palette.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("x${line.qty} ${line.unit} · ${line.unitPriceLabel {doc.money(it)}}", color = palette.muted, fontSize = 9.5.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(doc.money(line.amount), color = palette.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
            }
            doc.paymentRows().filter { it.kind != InvoiceRowKind.TOTAL }.forEach { row ->
                val due = row.kind == InvoiceRowKind.DUE
                Text(
                    "${row.label} : ${doc.money(row.amount)}", Modifier.fillMaxWidth(),
                    color = if (due) palette.hero else palette.muted, fontSize = 10.sp,
                    fontWeight = if (due) FontWeight.Bold else FontWeight.Normal, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(3.dp))
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    "TOTAL ${doc.money(doc.total)}",
                    Modifier.background(palette.accent, RoundedCornerShape(50)).padding(horizontal = 26.dp, vertical = 10.dp),
                    color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold
                )
            }
            if (doc.settled && doc.paid > 0L) {
                Spacer(Modifier.height(10.dp))
                Text(androidx.compose.ui.res.stringResource(R.string.ui_a76f5d8f4856), Modifier.fillMaxWidth(), color = palette.hero, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(10.dp))
            Text(doc.thanks, Modifier.fillMaxWidth(), color = palette.accent, fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            InvoiceLegalLine(doc, palette)
        }
    }
}

// ---------- Modèle Élégante (Chantier 17) ----------

/**
 * Facture raffinée : aucun bandeau coloré. En-tête centré (emblème,
 * nom en lettres classiques, contact), double filet, titre espacé,
 * tableau aux filets fins, totaux sans cadre coiffés d'un filet aux
 * couleurs de l'apparence, remerciement en italique classique.
 * Mêmes champs, dans le même ordre, que le rendu PDF.
 */
@Composable
private fun EleganteInvoiceView(doc: InvoiceDoc, palette: OpalinePalette, modifier: Modifier) {
    Column(
        modifier.background(Color.White, RoundedCornerShape(16.dp))
            .border(1.dp, palette.line, RoundedCornerShape(16.dp))
            .padding(horizontal = 22.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        InvoiceEmblem(doc.shop, 56.dp, palette.hero, palette.soft, palette.hero)
        Spacer(Modifier.height(10.dp))
        Text(doc.shop.name, color = palette.ink, fontSize = 20.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        doc.shop.contactLine().takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(3.dp))
            Text(it, color = palette.muted, fontSize = 10.5.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
        Spacer(Modifier.height(3.dp))
        Box(Modifier.width(64.dp).height(2.dp).background(palette.hero))
        Spacer(Modifier.height(14.dp))
        Text(androidx.compose.ui.res.stringResource(R.string.ui_7a0aa1554ac7), color = palette.ink, fontSize = 15.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, letterSpacing = 4.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(3.dp))
        Text("N° ${doc.number} · ${doc.dateLong}", color = palette.muted, fontSize = 10.5.sp, textAlign = TextAlign.Center)
        doc.customerName?.let {
            Spacer(Modifier.height(14.dp))
            Column(Modifier.fillMaxWidth()) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_50d7026e31bc), color = palette.muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text(it, color = palette.ink, fontSize = 12.5.sp)
            }
        }
        doc.sellerName?.let {
            Spacer(Modifier.height(6.dp))
            Text("Vendeur : $it", Modifier.fillMaxWidth(), color = palette.muted, fontSize = 10.5.sp)
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(androidx.compose.ui.res.stringResource(R.string.ui_29d94922512b), Modifier.weight(1f), color = palette.muted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
            Text(androidx.compose.ui.res.stringResource(R.string.ui_a258a8ef030a), Modifier.width(56.dp), color = palette.muted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(androidx.compose.ui.res.stringResource(R.string.ui_60c1e34b3db1), Modifier.width(78.dp), color = palette.muted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
            Text(androidx.compose.ui.res.stringResource(R.string.ui_947cc07e2b3e), Modifier.width(74.dp), color = palette.muted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
        }
        Spacer(Modifier.height(5.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
        doc.lines.forEach { line ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(line.name, Modifier.weight(1f), color = palette.ink, fontSize = 11.5.sp, fontFamily = FontFamily.Serif, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${line.qty} ${line.unit}", Modifier.width(56.dp), color = palette.ink, fontSize = 11.sp, textAlign = TextAlign.Center)
                Text(line.unitPriceLabel {moneyNumber(it)}, Modifier.width(78.dp), color = palette.ink, fontSize = 11.sp, textAlign = TextAlign.End)
                Text(moneyNumber(line.amount), Modifier.width(74.dp), color = palette.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
        }
        if (doc.lines.any { it.negotiated }) {
            Spacer(Modifier.height(4.dp))
            Text(androidx.compose.ui.res.stringResource(R.string.ui_486dcaa50b26), Modifier.fillMaxWidth(), color = palette.muted, fontSize = 9.sp)
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            Column(Modifier.widthIn(min = 230.dp, max = 290.dp)) {
                Box(Modifier.fillMaxWidth().height(1.5.dp).background(palette.hero))
                Spacer(Modifier.height(8.dp))
                doc.paymentRows().forEach { row ->
                    val total = row.kind == InvoiceRowKind.TOTAL
                    val strong = total || row.kind == InvoiceRowKind.DUE
                    val color = if (total) palette.hero else palette.ink
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(row.label, color = color, fontSize = if (total) 13.5.sp else 12.sp, fontFamily = if (total) FontFamily.Serif else FontFamily.Default, fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal)
                        Text(doc.money(row.amount), color = color, fontSize = if (total) 13.5.sp else 12.sp, fontFamily = if (total) FontFamily.Serif else FontFamily.Default, fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal)
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
        if (doc.settled && doc.paid > 0L) {
            Spacer(Modifier.height(12.dp))
            Text(androidx.compose.ui.res.stringResource(R.string.ui_a76f5d8f4856), Modifier.fillMaxWidth(), color = palette.hero, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(10.dp))
        Text(doc.thanks, Modifier.fillMaxWidth(), color = palette.ink, fontSize = 12.5.sp, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        InvoiceLegalLine(doc, palette)
    }
}

// ---------- Modèle Moderne (Chantier 17) ----------

/**
 * Facture directe : un bandeau plein aux couleurs de l'apparence
 * porte le titre « FACTURE » en grand, le numéro et la date ;
 * l'identité de la boutique suit sous le bandeau. En-tête de tableau
 * en bloc coloré, lignes zébrées, total en grand bloc pleine largeur.
 * Mêmes champs, dans le même ordre, que le rendu PDF.
 */
@Composable
private fun ModerneInvoiceView(doc: InvoiceDoc, palette: OpalinePalette, modifier: Modifier) {
    Column(
        modifier.background(Color.White, RoundedCornerShape(16.dp))
            .border(1.dp, palette.line, RoundedCornerShape(16.dp))
    ) {
        Row(
            Modifier.fillMaxWidth()
                .background(palette.hero, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(Modifier.weight(1f)) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_7a0aa1554ac7), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("N° ${doc.number}", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
            }
            Text(doc.dateLong, color = Color.White, fontSize = 10.5.sp, textAlign = TextAlign.End, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Column(Modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                InvoiceEmblem(doc.shop, 40.dp, palette.hero, palette.soft, palette.hero)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(doc.shop.name, color = palette.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    doc.shop.contactLine().takeIf { it.isNotBlank() }?.let {
                        Text(it, color = palette.muted, fontSize = 10.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            doc.customerName?.let {
                Spacer(Modifier.height(10.dp))
                Text("Client : $it", color = palette.ink, fontSize = 11.sp)
            }
            doc.sellerName?.let {
                Spacer(Modifier.height(4.dp))
                Text("Vendeur : $it", color = palette.muted, fontSize = 10.5.sp)
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().background(palette.accent, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_29d94922512b), Modifier.weight(1f), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text(androidx.compose.ui.res.stringResource(R.string.ui_a258a8ef030a), Modifier.width(56.dp), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(androidx.compose.ui.res.stringResource(R.string.ui_60c1e34b3db1), Modifier.width(78.dp), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                Text(androidx.compose.ui.res.stringResource(R.string.ui_947cc07e2b3e), Modifier.width(74.dp), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
            }
            doc.lines.forEachIndexed { index, line ->
                Row(
                    Modifier.fillMaxWidth()
                        .background(if (index % 2 == 1) palette.soft else Color.Transparent, RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(line.name, Modifier.weight(1f), color = palette.ink, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${line.qty} ${line.unit}", Modifier.width(56.dp), color = palette.ink, fontSize = 11.sp, textAlign = TextAlign.Center)
                    Text(line.unitPriceLabel {moneyNumber(it)}, Modifier.width(78.dp), color = palette.ink, fontSize = 11.sp, textAlign = TextAlign.End)
                    Text(moneyNumber(line.amount), Modifier.width(74.dp), color = palette.ink, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                }
            }
            if (doc.lines.any { it.negotiated }) {
                Spacer(Modifier.height(4.dp))
                Text(androidx.compose.ui.res.stringResource(R.string.ui_486dcaa50b26), color = palette.muted, fontSize = 9.sp)
            }
            Spacer(Modifier.height(12.dp))
            doc.paymentRows().filter { it.kind != InvoiceRowKind.TOTAL }.forEach { row ->
                val due = row.kind == InvoiceRowKind.DUE
                Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(row.label, color = palette.ink, fontSize = 11.5.sp, fontWeight = if (due) FontWeight.Bold else FontWeight.Normal)
                    Text(doc.money(row.amount), color = palette.ink, fontSize = 11.5.sp, fontWeight = if (due) FontWeight.Bold else FontWeight.Normal)
                }
                Spacer(Modifier.height(4.dp))
            }
            Row(
                Modifier.fillMaxWidth().background(palette.hero, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
            ) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_ab2882c86465), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(doc.money(doc.total), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            if (doc.settled && doc.paid > 0L) {
                Spacer(Modifier.height(12.dp))
                Text(androidx.compose.ui.res.stringResource(R.string.ui_a76f5d8f4856), Modifier.fillMaxWidth(), color = palette.hero, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(10.dp))
            Text(doc.thanks, Modifier.fillMaxWidth(), color = palette.ink, fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            InvoiceLegalLine(doc, palette)
        }
    }
}

// ---------- Modèle Boutique (Chantier 17) ----------

/**
 * Facture chaleureuse, pensée pour être partagée telle quelle :
 * feuille au fond teinté doux de l'apparence, identité de la boutique
 * en tête, bandeau plein pour le numéro et la date, articles et
 * paiements en cartes blanches arrondies, remerciement bien visible.
 * Mêmes champs, dans le même ordre, que le rendu PDF.
 */
@Composable
private fun BoutiqueInvoiceView(doc: InvoiceDoc, palette: OpalinePalette, modifier: Modifier) {
    Column(
        modifier.background(palette.soft, RoundedCornerShape(16.dp))
            .border(1.dp, palette.line, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            InvoiceEmblem(doc.shop, 48.dp, palette.hero, Color.White, palette.hero)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(doc.shop.name, color = palette.hero, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                doc.shop.contactLine().takeIf { it.isNotBlank() }?.let {
                    Text(it, color = palette.muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().background(palette.hero, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Facture ${doc.number}", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            Text(doc.dateLong, color = Color.White, fontSize = 10.5.sp)
        }
        if (doc.customerName != null || doc.sellerName != null) {
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)).padding(12.dp)
            ) {
                doc.customerName?.let {
                    Text("Client : $it", color = palette.ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
                doc.sellerName?.let {
                    if (doc.customerName != null) Spacer(Modifier.height(3.dp))
                    Text("Vendeur : $it", color = palette.muted, fontSize = 10.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)).padding(12.dp)
        ) {
            doc.lines.forEachIndexed { index, line ->
                if (index > 0) {
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
                    Spacer(Modifier.height(8.dp))
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(line.name, color = palette.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("x${line.qty} ${line.unit} · ${line.unitPriceLabel {doc.money(it)}}", color = palette.muted, fontSize = 9.5.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(doc.money(line.amount), color = palette.ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (doc.lines.any { it.negotiated }) {
                Spacer(Modifier.height(8.dp))
                Text(androidx.compose.ui.res.stringResource(R.string.ui_486dcaa50b26), color = palette.muted, fontSize = 9.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)).padding(12.dp)
        ) {
            doc.paymentRows().forEachIndexed { index, row ->
                val total = row.kind == InvoiceRowKind.TOTAL
                val strong = total || row.kind == InvoiceRowKind.DUE
                val color = if (total) palette.hero else palette.ink
                if (index > 0) Spacer(Modifier.height(5.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(row.label, color = color, fontSize = if (total) 12.5.sp else 11.5.sp, fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal)
                    Text(doc.money(row.amount), color = color, fontSize = if (total) 12.5.sp else 11.5.sp, fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
        if (doc.settled && doc.paid > 0L) {
            Spacer(Modifier.height(12.dp))
            Text(androidx.compose.ui.res.stringResource(R.string.ui_a76f5d8f4856), Modifier.fillMaxWidth(), color = palette.hero, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(12.dp))
        Text(doc.thanks, Modifier.fillMaxWidth(), color = palette.hero, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        InvoiceLegalLine(doc, palette)
    }
}

// ---------- Modèle Ticket ----------

@Composable
private fun TicketInvoiceView(doc: InvoiceDoc, palette: OpalinePalette, modifier: Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 320.dp)
                .background(Color.White, RoundedCornerShape(10.dp))
                .border(1.dp, palette.line, RoundedCornerShape(10.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            InvoiceEmblem(doc.shop, 40.dp, palette.hero, palette.soft, palette.hero)
            Spacer(Modifier.height(8.dp))
            Text(doc.shop.name, color = palette.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            doc.shop.addressLine().takeIf { it.isNotBlank() }?.let {
                Text(it, color = palette.muted, fontSize = 9.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            doc.shop.phone.trim().takeIf { it.isNotBlank() }?.let {
                Text(it, color = palette.muted, fontSize = 9.sp, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(8.dp))
            DashedDivider(palette.line)
            Spacer(Modifier.height(8.dp))
            Text("FACTURE ${doc.number}", color = palette.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(doc.dateLong, color = palette.muted, fontSize = 9.5.sp, textAlign = TextAlign.Center)
            doc.customerName?.let { Text("Client : $it", color = palette.ink, fontSize = 9.5.sp, textAlign = TextAlign.Center) }
            doc.sellerName?.let { Text("Vendeur : $it", color = palette.muted, fontSize = 9.5.sp, textAlign = TextAlign.Center) }
            Spacer(Modifier.height(8.dp))
            DashedDivider(palette.line)
            Spacer(Modifier.height(8.dp))
            doc.lines.forEach { line ->
                Column(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Text(line.name, Modifier.weight(1f), color = palette.ink, fontSize = 10.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.width(8.dp))
                        Text(doc.money(line.amount), color = palette.ink, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                    if (line.qty != "1") {
                        Text("${line.qty} ${line.unit} × ${line.unitPriceLabel {moneyNumber(it)}}", color = palette.muted, fontSize = 8.5.sp)
                    }
                }
                Spacer(Modifier.height(5.dp))
            }
            DashedDivider(palette.line)
            Spacer(Modifier.height(8.dp))
            doc.paymentRows().forEach { row ->
                val strong = row.kind == InvoiceRowKind.TOTAL || row.kind == InvoiceRowKind.DUE
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(row.label, color = palette.ink, fontSize = if (row.kind == InvoiceRowKind.TOTAL) 12.sp else 10.5.sp, fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal)
                    Text(doc.money(row.amount), color = palette.ink, fontSize = if (row.kind == InvoiceRowKind.TOTAL) 12.sp else 10.5.sp, fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal)
                }
                Spacer(Modifier.height(3.dp))
            }
            if (doc.settled && doc.paid > 0L) {
                Text(androidx.compose.ui.res.stringResource(R.string.ui_a76f5d8f4856), color = palette.hero, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
            }
            Text(doc.thanks, color = palette.ink, fontSize = 10.5.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text(doc.legalMention, color = palette.muted, fontSize = 8.sp, textAlign = TextAlign.Center)
            Text(androidx.compose.ui.res.stringResource(R.string.ui_4e22934d616b), color = palette.muted, fontSize = 8.sp, textAlign = TextAlign.Center)
        }
    }
}
