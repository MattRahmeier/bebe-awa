package com.cemcakmak.hydrotracker.presentation.onboarding

import androidx.compose.ui.Modifier
import com.cemcakmak.hydrotracker.presentation.common.riseIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Woman
import androidx.compose.material.icons.rounded.Man
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.cemcakmak.hydrotracker.data.models.*

@Composable
fun GenderStep(
    selectedGender: Gender,
    onGenderSelected: (Gender) -> Unit,
    title: String,
    description: String
) {
    OnboardingStepLayout(
        title = title,
        description = description
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Gender.entries.forEachIndexed { index, gender ->
                SelectionCard(
                    modifier = Modifier.riseIn(index),
                    title = stringResource(gender.labelResId),
                    description = stringResource(gender.greetingResId),
                    isSelected = selectedGender == gender,
                    onClick = { onGenderSelected(gender) },
                    icon = when (gender) {
                        Gender.MALE -> Icons.Rounded.Man
                        Gender.FEMALE -> Icons.Rounded.Woman
                        Gender.OTHER -> Icons.Rounded.Person
                    }
                )
            }
        }
    }
}

@Composable
@Preview
fun GenderStepPreview() {
    var selectedGender by remember { mutableStateOf(Gender.MALE) }
    GenderStep(
        selectedGender = selectedGender,
        onGenderSelected = { gender ->
            selectedGender = gender
        },
        title = "Select Your Gender",
        description = "This helps us tailor your hydration recommendations."
    )
}


@Composable
fun AgeStep(
    selectedAgeGroup: AgeGroup,
    onAgeGroupSelected: (AgeGroup) -> Unit,
    title: String,
    description: String
) {
    OnboardingStepLayout(
        title = title,
        description = description
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AgeGroup.entries.forEachIndexed { index, ageGroup ->
                SelectionCard(
                    modifier = Modifier.riseIn(index),
                    title = stringResource(ageGroup.labelResId),
                    description = stringResource(ageGroup.motivationResId),
                    isSelected = selectedAgeGroup == ageGroup,
                    onClick = { onAgeGroupSelected(ageGroup) },
                    icon = when (ageGroup) {
                        AgeGroup.YOUNG_ADULT_18_30 -> Icons.Rounded.Star
                        AgeGroup.ADULT_31_50 -> Icons.Rounded.Favorite
                        AgeGroup.MIDDLE_AGED_51_60 -> Icons.Rounded.Spa
                        AgeGroup.SENIOR_60_PLUS -> Icons.Rounded.LocalFlorist
                    }
                )
            }
        }
    }
}

@Composable
@Preview
fun AgeStepPreview() {
    var selectedAgeGroup by remember { mutableStateOf(AgeGroup.YOUNG_ADULT_18_30) }
    AgeStep(
        selectedAgeGroup = selectedAgeGroup,
        onAgeGroupSelected = { ageGroup ->
            selectedAgeGroup = ageGroup
        },
        title = "Select Your Age Group",
        description = "Your age influences your hydration needs."
    )
}

@Composable
fun ActivityStep(
    selectedActivityLevel: ActivityLevel,
    onActivityLevelSelected: (ActivityLevel) -> Unit,
    title: String,
    description: String
) {
    OnboardingStepLayout(
        title = title,
        description = description
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ActivityLevel.entries.forEachIndexed { index, activityLevel ->
                SelectionCard(
                    modifier = Modifier.riseIn(index),
                    title = stringResource(activityLevel.labelResId),
                    description = stringResource(activityLevel.hydrationTipResId),
                    isSelected = selectedActivityLevel == activityLevel,
                    onClick = { onActivityLevelSelected(activityLevel) },
                    icon = when (activityLevel) {
                        ActivityLevel.SEDENTARY -> Icons.Rounded.Chair
                        ActivityLevel.LIGHT -> Icons.AutoMirrored.Rounded.DirectionsWalk
                        ActivityLevel.MODERATE -> Icons.AutoMirrored.Rounded.DirectionsRun
                        ActivityLevel.ACTIVE -> Icons.Rounded.FitnessCenter
                        ActivityLevel.VERY_ACTIVE -> Icons.Rounded.LocalFireDepartment
                    }
                )
            }
        }
    }
}

@Composable
@Preview
fun ActivityStepPreview() {
    var selectedActivityLevel by remember { mutableStateOf(ActivityLevel.MODERATE) }
    ActivityStep(
        selectedActivityLevel = selectedActivityLevel,
        onActivityLevelSelected = { activityLevel ->
            selectedActivityLevel = activityLevel
        },
        title = "Select Your Activity Level",
        description = "Your activity level affects how much water you need."
    )
}
