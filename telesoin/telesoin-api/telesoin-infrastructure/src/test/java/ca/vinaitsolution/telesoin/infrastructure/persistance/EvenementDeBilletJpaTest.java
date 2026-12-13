package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.CategorieDeDemande;
import ca.vinaitsolution.telesoin.domain.billetterie.EvenementDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.Geste;
import ca.vinaitsolution.telesoin.domain.billetterie.NumeroDeReference;
import ca.vinaitsolution.telesoin.domain.billetterie.Ouverture;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.SaisieDeLaDemande;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** ADR-0258 — un fait de l'historique d'une demande, rangé puis relu tel quel par son entité. */
@DisplayName("Fait d'une demande de soutien en entité JPA (ADR-0105, ADR-0258)")
class EvenementDeBilletJpaTest {

    @Test
    @DisplayName("le fait garde son identifiant, sa demande et ses valeurs; la qualification garde sa priorité")
    void allerRetour() {
        Instant le = Instant.parse("2026-12-13T15:00:00Z");
        BilletDeSoutien billet = BilletDeSoutien.ouvrir(new Ouverture(UUID.randomUUID(),
                NumeroDeReference.de(2026, 7), new Geste(UUID.randomUUID(), "louise", le)),
                IdentifiantEtablissement.capitaleNationale(), new SaisieDeLaDemande(CategorieDeDemande.ANOMALIE,
                        "Objet", "Description.", PrioriteDeSoutien.P3))
                .qualifier(new Geste(UUID.randomUUID(), "soutien.a", le.plusSeconds(60)), PrioriteDeSoutien.P2);
        EvenementDuBillet qualification = billet.dernier();

        EvenementDeBilletJpa ligne = EvenementDeBilletJpa.de(billet, qualification, 1);

        assertThat(ligne.getId()).isEqualTo(qualification.identifiant());
        assertThat(ligne.billet()).isEqualTo(billet.identifiant());
        assertThat(ligne.versDomaine()).isEqualTo(qualification);
        assertThat(ligne.isNew()).isTrue();
    }
}
