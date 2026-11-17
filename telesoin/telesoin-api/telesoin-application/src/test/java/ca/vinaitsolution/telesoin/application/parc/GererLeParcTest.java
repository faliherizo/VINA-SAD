package ca.vinaitsolution.telesoin.application.parc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.domain.parc.EtatAppareil;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Logistique du parc : entrée, attribution, retour, désinfection.
 *
 * <p>Le cycle importe autant que les états qu'il traverse. Un appareil ne revient jamais du domicile
 * directement à la réserve : récupération, désinfection, puis stock. Court-circuiter ce chemin
 * revient à réattribuer un appareil non désinfecté — un risque d'infection, pas un défaut de
 * comptabilité.
 *
 * <p>L'autre règle qui compte : on n'attribue pas un appareil à quelqu'un qui n'est pas suivi.
 * L'appareil sortirait du stock, ne serait jamais réclamé, et disparaîtrait des compteurs de
 * réserve — c'est-à-dire du seul chiffre sur lequel le magasin décide de commander.
 */
@DisplayName("Parc d'appareils")
class GererLeParcTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI =
            IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private DepotsEnMemoire.Parc parc;
    private DepotsEnMemoire.Episodes episodes;
    private GererLeParc gerer;

    @BeforeEach
    void preparer() {
        parc = new DepotsEnMemoire.Parc();
        episodes = new DepotsEnMemoire.Episodes();
        gerer = new GererLeParc(parc, episodes, Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private ContexteAutorisation contexte(IdentifiantEtablissement etablissement, Role... roles) {
        return new ContexteAutorisation("magasinier", etablissement, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(List.of(roles)));
    }

    private ContexteAutorisation magasinier() {
        return contexte(CAPITALE, Role.ROLE_TS_PARC);
    }

    private void entrerUnOxymetre() {
        gerer.entrerEnParc(magasinier(),
                new GererLeParc.CommandeEntree("OX-1", FamilleAppareil.OXYMETRE, "Nonin 3230"));
    }

    private void ouvrirUnEpisode() {
        episodes.enregistrer(EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, CAPITALE, "MPOC-STD", 1, null),
                MAINTENANT.minus(Duration.ofDays(10)), "pilote.clinique"));
    }

    private GererLeParc.LigneParc seul() {
        return gerer.inventaire(magasinier(), null, null, Pagination.premiere()).elements()
                .getFirst();
    }

    @Nested
    @DisplayName("Entrée au parc")
    class Entree {

        @Test
        @DisplayName("un appareil entre en stock et se relit dans l'inventaire")
        void entrer() {
            entrerUnOxymetre();

            GererLeParc.LigneParc ligne = seul();
            assertThat(ligne.numeroDeSerie()).isEqualTo("OX-1");
            assertThat(ligne.famille()).isEqualTo(FamilleAppareil.OXYMETRE.name());
            assertThat(ligne.libelleFamille()).isEqualTo(FamilleAppareil.OXYMETRE.libelle());
            assertThat(ligne.modele()).isEqualTo("Nonin 3230");
            assertThat(ligne.etat()).isEqualTo(EtatAppareil.EN_STOCK.name());
            assertThat(ligne.usager()).isNull();
            assertThat(ligne.reattributions()).isZero();
        }

        @Test
        @DisplayName("deux appareils ne portent pas le même numéro de série")
        void numeroDeSerieUnique() {
            /*
             * Le numéro de série est ce par quoi une trame retrouve son usager. Deux appareils
             * homonymes enverraient leurs mesures au même dossier, et rien ne le signalerait.
             */
            entrerUnOxymetre();

            assertThatThrownBy(GererLeParcTest.this::entrerUnOxymetre)
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("porte déjà");
        }

        @Test
        @DisplayName("le même numéro peut exister dans un autre établissement")
        void numeroCloisonneParEtablissement() {
            entrerUnOxymetre();

            gerer.entrerEnParc(contexte(ABITIBI, Role.ROLE_TS_PARC),
                    new GererLeParc.CommandeEntree("OX-1", FamilleAppareil.OXYMETRE, "Nonin"));

            assertThat(gerer.compteurs(magasinier()).total()).isEqualTo(1);
            assertThat(gerer.compteurs(contexte(ABITIBI, Role.ROLE_TS_PARC)).total()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("Cycle de vie")
    class CycleDeVie {

        @Test
        @DisplayName("stock, attribution, activation, récupération, désinfection, stock")
        void bouclerLeCycle() {
            entrerUnOxymetre();
            ouvrirUnEpisode();

            gerer.attribuer(magasinier(), "OX-1", USAGER);
            assertThat(seul().etat()).isEqualTo(EtatAppareil.ATTRIBUE.name());
            assertThat(seul().usager()).isEqualTo(USAGER.toString());
            assertThat(seul().attribueA()).isEqualTo(MAINTENANT);
            assertThat(seul().reattributions()).isEqualTo(1);

            gerer.activer(magasinier(), "OX-1");
            assertThat(seul().etat()).isEqualTo(EtatAppareil.ACTIF.name());

            gerer.demanderLaRecuperation(magasinier(), "OX-1", "Fin de suivi");
            assertThat(seul().etat()).isEqualTo(EtatAppareil.EN_RECUPERATION.name());
            assertThat(seul().motif()).isEqualTo("Fin de suivi");

            gerer.mettreEnDesinfection(magasinier(), "OX-1");
            assertThat(seul().usager())
                    .as("l'appariement se rompt à la désinfection, non au retour")
                    .isNull();

            gerer.remettreEnStock(magasinier(), "OX-1");
            assertThat(seul().etat()).isEqualTo(EtatAppareil.EN_STOCK.name());
        }

        @Test
        @DisplayName("un appareil ne revient pas du domicile directement à la réserve")
        void pasDeRetourDirect() {
            entrerUnOxymetre();
            ouvrirUnEpisode();
            gerer.attribuer(magasinier(), "OX-1", USAGER);
            gerer.activer(magasinier(), "OX-1");

            assertThatThrownBy(() -> gerer.remettreEnStock(magasinier(), "OX-1"))
                    .as("sans désinfection, l'appareil serait réattribué tel qu'il est revenu")
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("on n'attribue pas un appareil à quelqu'un qui n'est pas suivi")
        void attributionSansSuivi() {
            entrerUnOxymetre();

            assertThatThrownBy(() -> gerer.attribuer(magasinier(), "OX-1", USAGER))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("jamais être réclamé");
            assertThat(seul().etat()).isEqualTo(EtatAppareil.EN_STOCK.name());
        }

        @Test
        @DisplayName("un défaut se signale et laisse sa trace")
        void signalerUnDefaut() {
            entrerUnOxymetre();

            gerer.signalerUnDefaut(magasinier(), "OX-1", "Capteur muet");

            assertThat(seul().etat()).isEqualTo(EtatAppareil.EN_DEFAUT.name());
            assertThat(seul().motif()).isEqualTo("Capteur muet");
        }

        @Test
        @DisplayName("un appareil inconnu, ou d'un autre établissement, est introuvable")
        void appareilIntrouvable() {
            entrerUnOxymetre();

            assertThatThrownBy(() -> gerer.activer(magasinier(), "OX-INEXISTANT"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> gerer.activer(contexte(ABITIBI, Role.ROLE_TS_PARC), "OX-1"))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Inventaire et compteurs")
    class InventaireEtCompteurs {

        @Test
        @DisplayName("l'inventaire se filtre par état et par famille")
        void filtres() {
            entrerUnOxymetre();
            gerer.entrerEnParc(magasinier(),
                    new GererLeParc.CommandeEntree("BAL-1", FamilleAppareil.BALANCE, "Withings"));
            ouvrirUnEpisode();
            gerer.attribuer(magasinier(), "OX-1", USAGER);

            assertThat(gerer.inventaire(magasinier(), EtatAppareil.EN_STOCK, null,
                    Pagination.premiere()).elements())
                    .extracting(GererLeParc.LigneParc::numeroDeSerie).containsExactly("BAL-1");
            assertThat(gerer.inventaire(magasinier(), null, FamilleAppareil.OXYMETRE,
                    Pagination.premiere()).elements())
                    .extracting(GererLeParc.LigneParc::numeroDeSerie).containsExactly("OX-1");
        }

        @Test
        @DisplayName("« chez l'usager » ne rend que les appareils qui lui sont attribués")
        void chezLUsager() {
            entrerUnOxymetre();
            gerer.entrerEnParc(magasinier(),
                    new GererLeParc.CommandeEntree("BAL-1", FamilleAppareil.BALANCE, "Withings"));
            ouvrirUnEpisode();
            gerer.attribuer(magasinier(), "OX-1", USAGER);

            assertThat(gerer.chezLUsager(magasinier(), USAGER))
                    .extracting(GererLeParc.LigneParc::numeroDeSerie).containsExactly("OX-1");
        }

        @Test
        @DisplayName("les compteurs distinguent la réserve de ce qui est en service")
        void compteurs() {
            /*
             * C'est sur la réserve, et sur elle seule, que le magasin décide de commander. La
             * confondre avec le total ferait croire à un parc disponible alors qu'il est chez les
             * usagers.
             */
            entrerUnOxymetre();
            gerer.entrerEnParc(magasinier(),
                    new GererLeParc.CommandeEntree("BAL-1", FamilleAppareil.BALANCE, "Withings"));
            gerer.entrerEnParc(magasinier(),
                    new GererLeParc.CommandeEntree("TEN-1", FamilleAppareil.TENSIOMETRE, "Omron"));
            ouvrirUnEpisode();
            gerer.attribuer(magasinier(), "OX-1", USAGER);
            gerer.signalerUnDefaut(magasinier(), "TEN-1", "Brassard percé");

            assertThat(gerer.compteurs(magasinier())).satisfies(compteurs -> {
                assertThat(compteurs.total()).isEqualTo(3);
                assertThat(compteurs.actifs()).isEqualTo(1);
                assertThat(compteurs.enReserve()).isEqualTo(1);
                assertThat(compteurs.reattributions()).isEqualTo(1);
                assertThat(compteurs.enDefautOuPerdus()).isEqualTo(1);
            });
        }
    }

    @Nested
    @DisplayName("Habilitations")
    class Habilitations {

        @Test
        @DisplayName("l'entrée au parc et le retour en stock appartiennent au magasin")
        void gestesDuMagasin() {
            ContexteAutorisation intervenante = contexte(CAPITALE, Role.ROLE_TS_INTERVENANT);

            assertThatThrownBy(() -> gerer.entrerEnParc(intervenante,
                    new GererLeParc.CommandeEntree("OX-2", FamilleAppareil.OXYMETRE, "Nonin")))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.remettreEnStock(intervenante, "OX-1"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.mettreEnDesinfection(intervenante, "OX-1"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.activer(intervenante, "OX-1"))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("chaque geste du parc refuse un compte sans le rôle qui lui correspond")
        void chaquePorteRefuse() {
            /*
             * Une porte oubliée ne se voit pas : l'écran ne propose pas le bouton, et le geste
             * reste possible par appel direct. Chacune est donc éprouvée, une à une.
             */
            entrerUnOxymetre();
            ouvrirUnEpisode();
            ContexteAutorisation sansDroit = contexte(CAPITALE);

            assertThatThrownBy(() -> gerer.attribuer(sansDroit, "OX-1", USAGER))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.signalerUnDefaut(sansDroit, "OX-1", "Motif"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.demanderLaRecuperation(sansDroit, "OX-1", "Motif"))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(seul().etat())
                    .as("aucun refus n'a modifié l'appareil")
                    .isEqualTo(EtatAppareil.EN_STOCK.name());
        }

        @Test
        @DisplayName("l'intervenante signale un défaut et demande une récupération")
        void gestesDuTerrain() {
            /*
             * C'est elle qui constate au domicile qu'un appareil ne fonctionne plus. L'obliger à
             * passer par le magasin ferait attendre l'usager, ou ferait taire le signalement.
             */
            entrerUnOxymetre();
            ContexteAutorisation intervenante = contexte(CAPITALE, Role.ROLE_TS_INTERVENANT);

            gerer.signalerUnDefaut(intervenante, "OX-1", "Ne s'allume plus");

            assertThat(seul().etat()).isEqualTo(EtatAppareil.EN_DEFAUT.name());
        }

        @Test
        @DisplayName("l'agent d'inscription attribue : c'est lui qui prépare le départ")
        void lAgentDInscriptionAttribue() {
            entrerUnOxymetre();
            ouvrirUnEpisode();

            gerer.attribuer(contexte(CAPITALE, Role.ROLE_TS_INSCRIPTION), "OX-1", USAGER);

            assertThat(seul().etat()).isEqualTo(EtatAppareil.ATTRIBUE.name());
        }

        @Test
        @DisplayName("l'inventaire et les compteurs sont plus largement ouverts que les gestes")
        void lecture() {
            entrerUnOxymetre();

            for (Role role : List.of(Role.ROLE_TS_PARC, Role.ROLE_TS_INTERVENANT,
                    Role.ROLE_TS_PILOTAGE)) {
                assertThat(gerer.inventaire(contexte(CAPITALE, role), null, null,
                        Pagination.premiere()).elements()).as("inventaire pour %s", role)
                        .hasSize(1);
            }
            assertThat(gerer.compteurs(contexte(CAPITALE, Role.ROLE_TS_EXTRACTION)))
                    .as("l'évaluation compte le parc sans le manœuvrer")
                    .isNotNull();
        }

        @Test
        @DisplayName("sans aucun rôle, rien n'est lisible")
        void sansRole() {
            entrerUnOxymetre();
            ContexteAutorisation sansDroit = contexte(CAPITALE);

            assertThatThrownBy(() -> gerer.inventaire(sansDroit, null, null, Pagination.premiere()))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.chezLUsager(sansDroit, USAGER))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> gerer.compteurs(sansDroit)).isInstanceOf(AccesRefuse.class);
        }
    }
}
