package com.openlattice.chronicle.study

import com.fasterxml.jackson.annotation.JsonSubTypes
import com.fasterxml.jackson.annotation.JsonTypeInfo
import com.openlattice.chronicle.collection.CollectionSettings
import com.openlattice.chronicle.notifications.StudyNotificationSettings
import com.openlattice.chronicle.survey.SurveySettings
import com.openlattice.chronicle.timeusediary.TimeUseDiarySettings

/**
 *
 * @author Matthew Tamayo-Rios &lt;matthew@getmethodic.com&gt;
 */
// Stored settings carry the class name as "@class"; only these subtypes are accepted.
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "@class")
@JsonSubTypes(
    JsonSubTypes.Type(value = CollectionSettings::class, name = "com.openlattice.chronicle.collection.CollectionSettings"),
    JsonSubTypes.Type(value = StudyNotificationSettings::class, name = "com.openlattice.chronicle.notifications.StudyNotificationSettings"),
    JsonSubTypes.Type(value = TimeUseDiarySettings::class, name = "com.openlattice.chronicle.timeusediary.TimeUseDiarySettings"),
    JsonSubTypes.Type(value = SurveySettings::class, name = "com.openlattice.chronicle.survey.SurveySettings"),
    JsonSubTypes.Type(value = StudyParticipantPolicy::class, name = "com.openlattice.chronicle.study.StudyParticipantPolicy"),
    JsonSubTypes.Type(value = StudyWithdrawalSetting::class, name = "com.openlattice.chronicle.study.StudyWithdrawalSetting"),
    JsonSubTypes.Type(value = AppUsageSurveySetting::class, name = "com.openlattice.chronicle.study.AppUsageSurveySetting"),
    JsonSubTypes.Type(value = CollectionModeSetting::class, name = "com.openlattice.chronicle.study.CollectionModeSetting"),
    JsonSubTypes.Type(value = SilenceFormSetting::class, name = "com.openlattice.chronicle.study.SilenceFormSetting"),
)
public interface StudySetting