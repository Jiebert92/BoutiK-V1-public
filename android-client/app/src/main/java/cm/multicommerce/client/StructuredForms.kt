package cm.multicommerce.client

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Shared section renderer; no synthetic entities, validation or database side effects. */
@Composable fun StructuredFields(title: String,labels: List<String>,indices: List<Int> = labels.indices.toList(),
    field: @Composable (Int)->Unit) {
    val groups=FormSectionPolicy.groups(labels,indices)
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        groups.forEachIndexed {number,entry ->
            FormSubsection(title,entry.title,number+1)
            entry.indices.forEach {index ->field(index)}
        }
    }
}

@Composable fun FormSubsection(journey: String,section: String,number: Int=0) {
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(6.dp)) {
        HorizontalDivider()
        Text(journey,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text(if(number>0)"$number · $section" else section,style=MaterialTheme.typography.titleMedium)
    }
}
