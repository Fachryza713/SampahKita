# Aturan R8 khusus SampahKita (build release: isMinifyEnabled + isShrinkResources).

# Model Firestore (DTO) dibaca/ditulis lewat refleksi oleh CustomClassMapper
# (`toObject<XDto>()`, `set(dto)`): nama kelas, konstruktor tanpa argumen, getter/setter,
# dan anotasi @DocumentId/@ServerTimestamp harus tetap utuh.
-keep class com.sampahkita.app.data.remote.dto.** { *; }

# Signature: tipe generik `List<ItemTiketDto>` dibaca saat deserialisasi.
# RuntimeVisibleAnnotations: @DocumentId dan @ServerTimestamp dibaca saat runtime.
-keepattributes Signature,RuntimeVisibleAnnotations,AnnotationDefault

# Credential Manager (login Google): provider Play Services dimuat lewat refleksi.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** {
  *;
}
