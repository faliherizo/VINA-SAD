package ca.vinaitsolution.telesoin.infrastructure.assistance;

import ca.vinaitsolution.telesoin.domain.assistance.AssistantConversationnel;
import org.junit.jupiter.api.DisplayName;

/** L'assistant local — la doublure de la démonstration — tient le contrat de l'assistant, règles de jugement comprises. */
@DisplayName("Assistant local — contrat de l'assistant du domicile")
class AssistantLocalContratTest extends ContratDAssistantTest {

    @Override
    protected AssistantConversationnel assistant() {
        return new AssistantLocal();
    }
}
