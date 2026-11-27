# `:core:domain`

Optional domain layer housing stateless UseCase classes (`operator fun invoke(...)`) that combine or transform repository streams from `:core:data` into `:core:model` types for ViewModels.

No UseCases are needed in the core-only foundation because `MainActivityViewModel` observes `UserDataRepository.userData` directly.
