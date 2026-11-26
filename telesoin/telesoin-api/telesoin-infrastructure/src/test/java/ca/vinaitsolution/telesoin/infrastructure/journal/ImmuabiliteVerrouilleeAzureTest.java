package ca.vinaitsolution.telesoin.infrastructure.journal;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncragesInjoignable;
import com.azure.storage.blob.models.BlobContainerProperties;
import com.azure.storage.blob.models.BlobImmutabilityPolicy;
import com.azure.storage.blob.models.BlobImmutabilityPolicyMode;
import com.azure.storage.blob.models.BlobProperties;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** La garde de production du coffre Azure Blob (ADR-0134) : ce qu'elle admet, et chaque raison de refuser. */
@DisplayName("Garde d'immuabilité verrouillée du coffre Azure Blob (Devis 16.14, ADR-0134)")
class ImmuabiliteVerrouilleeAzureTest {

    private static final OffsetDateTime CREE = OffsetDateTime.of(2026, 11, 26, 12, 0, 0, 0, ZoneOffset.UTC);
    private final ImmuabiliteVerrouilleeAzure garde = new ImmuabiliteVerrouilleeAzure(Duration.ofDays(366));

    private static BlobContainerProperties conteneur(Boolean immuableParVersion) {
        return new BlobContainerProperties(Map.of(), "etag", CREE, null, null, null, null, true, false, null, false,
                immuableParVersion);
    }

    private static BlobProperties temoin(BlobImmutabilityPolicy politique, OffsetDateTime creation) {
        BlobProperties proprietes = mock(BlobProperties.class);
        when(proprietes.getImmutabilityPolicy()).thenReturn(politique);
        when(proprietes.getCreationTime()).thenReturn(creation);
        return proprietes;
    }

    private static BlobImmutabilityPolicy politique(BlobImmutabilityPolicyMode mode, OffsetDateTime echeance) {
        return new BlobImmutabilityPolicy().setPolicyMode(mode).setExpiryTime(echeance);
    }

    @Test
    @DisplayName("le conteneur doit porter l'immuabilité au niveau de la version : vraie, admis; fausse ou inconnue, refus")
    void conteneur() {
        assertThatCode(() -> garde.exigerDuConteneur(conteneur(true))).doesNotThrowAnyException();
        for (Boolean valeur : new Boolean[] {false, null}) {
            assertThatThrownBy(() -> garde.exigerDuConteneur(conteneur(valeur)))
                    .isInstanceOf(CoffreDesAncragesInjoignable.class).hasMessageContaining("politique par défaut verrouillée");
        }
    }

    @Test
    @DisplayName("un témoin verrouillé jusqu'à au moins 366 jours après sa création est admis")
    void temoinAdmis() {
        assertThatCode(() -> garde.exigerDuTemoin(temoin(politique(BlobImmutabilityPolicyMode.LOCKED,
                CREE.plusDays(366)), CREE))).doesNotThrowAnyException();
        assertThatCode(() -> garde.exigerDuTemoin(temoin(politique(BlobImmutabilityPolicyMode.LOCKED,
                CREE.plusYears(7)), CREE))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("sans politique, déverrouillé, sans échéance, sans date de création ou trop court : refus")
    void temoinRefuse() {
        BlobProperties[] refuses = {
            temoin(null, CREE),
            temoin(politique(BlobImmutabilityPolicyMode.UNLOCKED, CREE.plusYears(7)), CREE),
            temoin(politique(BlobImmutabilityPolicyMode.MUTABLE, CREE.plusYears(7)), CREE),
            temoin(politique(BlobImmutabilityPolicyMode.LOCKED, null), CREE),
            temoin(politique(BlobImmutabilityPolicyMode.LOCKED, CREE.plusYears(7)), null),
            temoin(politique(BlobImmutabilityPolicyMode.LOCKED, CREE.plusDays(365)), CREE)};
        for (BlobProperties refuse : refuses) {
            assertThatThrownBy(() -> garde.exigerDuTemoin(refuse)).isInstanceOf(CoffreDesAncragesInjoignable.class)
                    .hasMessageContaining("366 jours");
        }
    }
}
