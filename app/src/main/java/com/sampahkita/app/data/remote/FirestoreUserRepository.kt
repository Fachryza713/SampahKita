package com.sampahkita.app.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.toObject
import com.sampahkita.app.data.model.User
import com.sampahkita.app.data.repository.UserRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreUserRepository(private val db: FirebaseFirestore) : UserRepository {

    override fun user(id: String): Flow<User?> =
        db.collection(FirestorePaths.USERS).document(id).snapshotFlow()
            .map { it.toObject<UserDto>()?.toDomain() }

    override suspend fun getUser(id: String): User? =
        db.collection(FirestorePaths.USERS).document(id).get().await().toObject<UserDto>()?.toDomain()
}
