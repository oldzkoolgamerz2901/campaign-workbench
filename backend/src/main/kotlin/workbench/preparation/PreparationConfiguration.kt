package workbench.preparation

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import workbench.campaigns.api.Campaigns
import workbench.platform.api.Transactions
import workbench.preparation.application.*

@Configuration
class PreparationConfiguration {
    @Bean fun cardChanges(store: SessionStore, images: PreparationImageStore, play: workbench.preparation.api.SceneConsequences) = CardChangeService(store, images, play)
    @Bean fun preparedCardService(preparation: PreparationService, writing: workbench.writing.api.SessionDrafts, tx: Transactions) = PreparedCardService(preparation, writing, tx)
    @Bean fun sessionLibraryService(campaigns: Campaigns, library: workbench.writing.api.CardLibraries, preparation: PreparationService, tx: Transactions) = SessionLibraryService(campaigns, library, preparation, tx)
    @Bean fun preparationTransfers(service: PreparationService, images: PreparationImageStore) = PreparationTransferFacade(service, images)
    @Bean fun preparedArtworkService(preparation: PreparationService, tx: Transactions) = PreparedArtworkService(preparation, tx)
    @Bean fun preparationService(campaigns: Campaigns, store: SessionStore, tx: Transactions, markdown: PreparationMarkdown, writing: workbench.writing.api.SessionDrafts, images: PreparationImageStore) = PreparationService(campaigns, store, tx, markdown, writing, images)
}
