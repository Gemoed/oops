# `:core:database`

Configured with `lore.android.library`, `lore.android.room`, and `lore.hilt`.
Schema export directory: `core/database/schemas`.

Per the core-only foundation specification, `@Database`, `@Entity`, and DAO classes are omitted until the first relational persistence feature (e.g., bookmarks or history) is implemented—preventing dummy entities and empty `@Database` compilation errors.
