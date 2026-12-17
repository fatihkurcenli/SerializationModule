package com.autumnsun.navigator

/**
 * Feature'ların [NavigatorViewModel.navigate] ile gönderdiği sayfa geçişi event'leri.
 *
 * Feature'lar birbirini tanımaz; hangi event'in hangi ekranı açacağına yalnızca app modülü karar verir.
 */
sealed interface NavigationEvent {

    /** Profil detay ekranını açar. [profileJson], `profile.toJson(UserProfile.serializer())` çıktısıdır. */
    data class OpenProfileDetail(val profileJson: String) : NavigationEvent

    /** dummyjson'dan çekilen todo listesini açar. */
    data object OpenTodos : NavigationEvent

    /** Bir önceki ekrana döner; back stack boşsa Activity kapanır. */
    data object Back : NavigationEvent
}
