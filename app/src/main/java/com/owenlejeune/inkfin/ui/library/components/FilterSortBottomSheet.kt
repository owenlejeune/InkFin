package com.owenlejeune.inkfin.ui.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.owenlejeune.inkfin.R
import com.owenlejeune.inkfin.ui.library.FilterStatus
import com.owenlejeune.inkfin.ui.library.SortOption

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterSortBottomSheetContent(
    sortOption: SortOption,
    filterStatus: FilterStatus,
    onSortOptionSelect: (SortOption) -> Unit,
    onFilterStatusSelect: (FilterStatus) -> Unit,
    onReset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.title_filter_and_sort),
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (sortOption != SortOption.NAME_ASC || filterStatus != FilterStatus.ALL) {
                TextButton(onClick = onReset) {
                    Text(text = stringResource(R.string.btn_reset))
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Sort Section
        Text(
            text = stringResource(R.string.label_sort_by),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = sortOption == SortOption.NAME_ASC,
                onClick = { onSortOptionSelect(SortOption.NAME_ASC) },
                label = { Text(stringResource(R.string.sort_name_asc)) }
            )
            FilterChip(
                selected = sortOption == SortOption.NAME_DESC,
                onClick = { onSortOptionSelect(SortOption.NAME_DESC) },
                label = { Text(stringResource(R.string.sort_name_desc)) }
            )
            FilterChip(
                selected = sortOption == SortOption.AUTHOR_ASC,
                onClick = { onSortOptionSelect(SortOption.AUTHOR_ASC) },
                label = { Text(stringResource(R.string.sort_author_asc)) }
            )
            FilterChip(
                selected = sortOption == SortOption.AUTHOR_DESC,
                onClick = { onSortOptionSelect(SortOption.AUTHOR_DESC) },
                label = { Text(stringResource(R.string.sort_author_desc)) }
            )
            FilterChip(
                selected = sortOption == SortOption.PROGRESS_DESC,
                onClick = { onSortOptionSelect(SortOption.PROGRESS_DESC) },
                label = { Text(stringResource(R.string.sort_progress_desc)) }
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Filter Section
        Text(
            text = stringResource(R.string.label_filter_by),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = filterStatus == FilterStatus.ALL,
                onClick = { onFilterStatusSelect(FilterStatus.ALL) },
                label = { Text(stringResource(R.string.filter_status_all)) }
            )
            FilterChip(
                selected = filterStatus == FilterStatus.UNREAD,
                onClick = { onFilterStatusSelect(FilterStatus.UNREAD) },
                label = { Text(stringResource(R.string.filter_status_unread)) }
            )
            FilterChip(
                selected = filterStatus == FilterStatus.IN_PROGRESS,
                onClick = { onFilterStatusSelect(FilterStatus.IN_PROGRESS) },
                label = { Text(stringResource(R.string.filter_status_in_progress)) }
            )
            FilterChip(
                selected = filterStatus == FilterStatus.COMPLETED,
                onClick = { onFilterStatusSelect(FilterStatus.COMPLETED) },
                label = { Text(stringResource(R.string.filter_status_completed)) }
            )
            FilterChip(
                selected = filterStatus == FilterStatus.FAVORITES,
                onClick = { onFilterStatusSelect(FilterStatus.FAVORITES) },
                label = { Text(stringResource(R.string.filter_status_favorites)) }
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
