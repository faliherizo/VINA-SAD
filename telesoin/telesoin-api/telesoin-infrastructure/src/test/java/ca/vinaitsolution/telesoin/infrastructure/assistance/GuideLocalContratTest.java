package ca.vinaitsolution.telesoin.infrastructure.assistance;

import ca.vinaitsolution.telesoin.domain.assistance.GuideDeLApplication;
import org.junit.jupiter.api.DisplayName;

/** Le guide local — la doublure de la démonstration — tient le contrat du guide, règles de jugement comprises. */
@DisplayName("Guide local — contrat du guide de l'application")
class GuideLocalContratTest extends ContratDuGuideTest {

    @Override
    protected GuideDeLApplication guide() {
        return new GuideLocal();
    }
}
