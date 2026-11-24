package gr.orthodox.synaxarion.data.remote

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate
import javax.inject.Inject

/** Release builds: content comes only from the bundled seed and the published data batches. */
class NoRemoteContentSource @Inject constructor() : RemoteContentSource {
    override val usesSampleData = true
    override fun covers(date: LocalDate) = false
    override suspend fun ensureDay(date: LocalDate) = Unit
    override suspend fun ensureEntryText(entryId: String) = Unit
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RemoteContentModule {
    @Binds
    abstract fun bindRemoteContentSource(source: NoRemoteContentSource): RemoteContentSource
}
