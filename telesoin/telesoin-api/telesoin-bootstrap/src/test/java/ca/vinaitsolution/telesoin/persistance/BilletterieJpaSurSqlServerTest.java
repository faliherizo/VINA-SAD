package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.Billetterie;
import ca.vinaitsolution.telesoin.domain.billetterie.CategorieDeDemande;
import ca.vinaitsolution.telesoin.domain.billetterie.Geste;
import ca.vinaitsolution.telesoin.domain.billetterie.Ouverture;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.SaisieDeLaDemande;
import ca.vinaitsolution.telesoin.domain.billetterie.SuiviDesBillets;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.persistance.BilletterieJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.ContratDeLaBilletterie;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * ADR-0105, ADR-0258 — la billetterie du soutien sur SQL Server réel, sous le compte de l'application soumis à la
 * Security Policy : le contrat des ports, commun au double en mémoire et à PostgreSQL, dont la réservation des numéros
 * par le compteur de la couche SQL par SGBD ({@code merge … with (updlock, holdlock) … output}) sous des ouvertures
 * simultanées.
 */
@DisplayName("Billetterie du soutien sur SQL Server (Devis 14.1, 14.2; ADR-0105, ADR-0258)")
class BilletterieJpaSurSqlServerTest extends ContratJpaSurSqlServer {

    @Autowired private BilletterieJpa billetterie;

    @Nested
    @DisplayName("Contrat des ports Billetterie et SuiviDesBillets")
    class Contrat extends ContratDeLaBilletterie {

        private IdentifiantEtablissement etablissement;

        @Override
        protected Billetterie billetterie() {
            return billetterie;
        }

        @Override
        protected SuiviDesBillets suivi() {
            return billetterie;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            if (etablissement == null) {
                etablissement = etablissementNeuf();
            }
            return etablissement;
        }

        @Override
        protected <T> T dans(IdentifiantEtablissement ici, Supplier<T> traitement) {
            return sous(ici, traitement);
        }
    }

    @Test
    @DisplayName("sous un établissement, la demande d'un autre n'existe pas")
    void demandeDUnAutreEtablissement() {
        IdentifiantEtablissement a = etablissementNeuf();
        IdentifiantEtablissement b = etablissementNeuf();
        BilletDeSoutien deB = sous(b, () -> {
            BilletDeSoutien billet = BilletDeSoutien.ouvrir(new Ouverture(UUID.randomUUID(),
                    billetterie.reserverUnNumero(2199), new Geste(UUID.randomUUID(), "louise", Instant.now())), b,
                    new SaisieDeLaDemande(CategorieDeDemande.UTILISATION, "Objet", "Description.",
                            PrioriteDeSoutien.P4));
            billetterie.ouvrir(billet);
            return billet;
        });

        assertThat(sous(a, () -> billetterie.billet(deB.identifiant()))).isEmpty();
        assertThat(sous(a, () -> billetterie.de(b))).isEmpty();
        assertThat(sous(b, () -> billetterie.billet(deB.identifiant()))).isPresent();
    }
}
