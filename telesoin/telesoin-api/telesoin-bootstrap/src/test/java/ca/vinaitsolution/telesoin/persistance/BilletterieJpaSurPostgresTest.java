package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.Billetterie;
import ca.vinaitsolution.telesoin.domain.billetterie.CategorieDeDemande;
import ca.vinaitsolution.telesoin.domain.billetterie.Geste;
import ca.vinaitsolution.telesoin.domain.billetterie.OccurrenceDIncident;
import ca.vinaitsolution.telesoin.domain.billetterie.Ouverture;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.SaisieDeLaDemande;
import ca.vinaitsolution.telesoin.domain.billetterie.SuiviDesBillets;
import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLExport;
import ca.vinaitsolution.telesoin.infrastructure.persistance.BilletterieJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.ContratDeLaBilletterie;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * ADR-0105, ADR-0258 — la billetterie du soutien sur la vraie base : le contrat des ports, commun au double en mémoire; l'ajout
 * seul tenu par la base; le cloisonnement par établissement (ADR-0090) — une demande d'un autre établissement n'existe
 * pas, une demande de la supervision est commune et s'écrit sous le contournement nommé.
 */
@DisplayName("Billetterie du soutien sur PostgreSQL (Devis 14.1, 14.2; ADR-0105)")
class BilletterieJpaSurPostgresTest extends SurPostgresReel {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private BilletterieJpa billetterie;
    @Autowired private CloisonnementDeLaBase cloisonnement;

    @Nested
    @DisplayName("Contrat des ports Billetterie et SuiviDesBillets")
    class Contrat extends ContratDeLaBilletterie {

        /* Inscrit au premier besoin, sous les droits de préparation de l'essai (PrepareCommeLesMigrations). */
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
                etablissement = nouvelEtablissement();
            }
            return etablissement;
        }

        @Override
        protected <T> T dans(IdentifiantEtablissement ici, Supplier<T> traitement) {
            return cloisonnement.restreindreA(ici, traitement);
        }
    }

    private BilletDeSoutien ouvrir(IdentifiantEtablissement etablissement) {
        BilletDeSoutien billet = BilletDeSoutien.ouvrir(new Ouverture(UUID.randomUUID(),
                billetterie.reserverUnNumero(2199), new Geste(UUID.randomUUID(), "louise", Instant.now())),
                etablissement, new SaisieDeLaDemande(CategorieDeDemande.UTILISATION, "Objet", "Description.",
                        PrioriteDeSoutien.P4));
        billetterie.ouvrir(billet);
        return billet;
    }

    @Test
    @DisplayName("ajout seul : ni modification, ni effacement, ni troncature, demande comme historique")
    void ajoutSeul() {
        BilletDeSoutien billet = ouvrir(nouvelEtablissement());
        assertThatThrownBy(() -> jdbc.update("update billet_de_soutien set objet = 'x' where identifiant = ?",
                billet.identifiant())).isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from evenement_de_billet where billet = ?",
                billet.identifiant())).isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("update evenement_de_billet set texte = 'x' where billet = ?",
                billet.identifiant())).isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.execute("truncate evenement_de_billet cascade"))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("la base refuse une demande sans origine, une priorité hors qualification et une note interne "
            + "qui n'est pas un commentaire")
    void contraintes() {
        assertThatThrownBy(() -> jdbc.update("""
                insert into billet_de_soutien (identifiant, numero, categorie, objet, description, gravite_declaree,
                    ouvert_a) values (?, 'SOU-2199-999999', 'ANOMALIE', 'o', 'd', 'P1', now())""", UUID.randomUUID()))
                .isInstanceOf(DataAccessException.class);
        BilletDeSoutien billet = ouvrir(nouvelEtablissement());
        String fait = "insert into evenement_de_billet (identifiant, billet, etablissement, rang, nature, auteur, "
                + "survenu_a, texte, interne, priorite) values (?, ?, ?, ?, ?, 'a', now(), 't', ?, ?)";
        String code = billet.etablissement().orElseThrow().code();
        assertThatThrownBy(() -> jdbc.update(fait, UUID.randomUUID(), billet.identifiant(), code, 5, "COMMENTAIRE",
                false, "P1")).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update(fait, UUID.randomUUID(), billet.identifiant(), code, 6, "RESOLUTION",
                true, null)).isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("cloisonnement : sous un établissement, la demande d'un autre n'existe pas; celle de la supervision, "
            + "commune, se lit et s'écrit sous le contournement nommé")
    void cloisonnement() {
        IdentifiantEtablissement a = nouvelEtablissement();
        IdentifiantEtablissement b = nouvelEtablissement();
        BilletDeSoutien deB = ouvrir(b);
        EmpreinteDAlerte empreinte = new EmpreinteDAlerte(UUID.randomUUID().toString().replace("-", "")
                .substring(0, 16));

        BilletDeSoutien commune = cloisonnement.restreindreA(a, () -> {
            assertThat(billetterie.billet(deB.identifiant())).isEmpty();
            assertThat(billetterie.de(b)).isEmpty();
            BilletDeSoutien supervision = BilletDeSoutien.ouvrirPourUnIncident(new Ouverture(UUID.randomUUID(),
                    billetterie.reserverUnNumero(2199), new Geste(UUID.randomUUID(), BilletDeSoutien.SUPERVISION,
                    Instant.now())), new OccurrenceDIncident(empreinte, Instant.now(), "TelesoinEssai", ""),
                    PrioriteDeSoutien.P1, UUID.randomUUID());
            billetterie.ouvrir(supervision);
            return supervision;
        });

        assertThat(cloisonnement.restreindreA(b, () -> billetterie.ouvertesPourLAlerte(empreinte)))
                .extracting(BilletDeSoutien::identifiant).containsExactly(commune.identifiant());
        for (String table : new String[] {"billet_de_soutien", "evenement_de_billet"}) {
            assertThat(jdbc.queryForObject("select relrowsecurity from pg_class where relname = ?", Boolean.class,
                    table)).as(table).isTrue();
        }
    }

    @Test
    @DisplayName("demandes et historique partent avec l'export de l'établissement; le compteur de la plateforme, non")
    void export() {
        assertThat(new PerimetreDeLExport().exclusions()).anySatisfy(exclusion -> {
            assertThat(exclusion.objet()).isEqualTo("compteur_de_billets");
            assertThat(exclusion.motif()).contains("ADR-0105");
        });
        assertThat(new PerimetreDeLExport().exclusions()).noneMatch(exclusion ->
                exclusion.objet().equals("billet_de_soutien") || exclusion.objet().equals("evenement_de_billet"));
    }
}
