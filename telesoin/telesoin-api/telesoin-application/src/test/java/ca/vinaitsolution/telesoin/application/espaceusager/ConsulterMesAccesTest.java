package ca.vinaitsolution.telesoin.application.espaceusager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Ce qu'un proche aidant voit de ses propres accès.
 *
 * <p>C'est le seul écran où quelqu'un peut vérifier <strong>ce à quoi il a droit</strong> plutôt que
 * de le découvrir en butant sur un refus. Deux erreurs y seraient graves et invisibles : afficher
 * un accès révoqué, qui ferait croire à un droit qu'on n'a plus ; ou annoncer un protocole de suivi
 * après la clôture de l'épisode, qui ferait croire à une surveillance terminée depuis des mois.
 */
@DisplayName("Mes accès")
class ConsulterMesAccesTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantUsager AUTRE_USAGER =
            IdentifiantUsager.de("22222222-2222-4222-8222-222222222222");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI =
            IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private DepotsEnMemoire.Consentements consentements;
    private DepotsEnMemoire.Episodes episodes;
    private DepotsEnMemoire.Usagers usagers;
    private ConsulterMesAcces consulter;

    @BeforeEach
    void preparer() {
        consentements = new DepotsEnMemoire.Consentements();
        episodes = new DepotsEnMemoire.Episodes();
        usagers = new DepotsEnMemoire.Usagers();
        consulter = new ConsulterMesAcces(new ConsulterMesAcces.Sources(consentements, episodes, usagers),
                new ReferentielsDEssai().consultation(),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private ContexteAutorisation proche() {
        return new ContexteAutorisation("proche.1", CAPITALE, Set.of(),
                EnumSet.of(Role.ROLE_TS_PROCHE));
    }

    private Consentement accorder(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
                                  PorteeConsentement portee) {
        Consentement consentement = Consentement.accorder(usager, etablissement,
                new Consentement.Beneficiaire("proche.1", TypesDeBeneficiaireDEssai.PROCHE_AIDANT, portee),
                MAINTENANT.minus(Duration.ofDays(2)), "inf.tremblay");
        consentements.enregistrer(consentement);
        return consentement;
    }

    private void ouvrirUnEpisode(IdentifiantUsager usager) {
        episodes.enregistrer(EpisodeSuivi.activer(
                new OuvertureEpisode(usager, CAPITALE, "MPOC-STD", 1, null),
                MAINTENANT.minus(Duration.ofDays(10)), "pilote.clinique"));
    }

    @Test
    @DisplayName("il voit le lien, sa portée, et le protocole du suivi en cours")
    void mesAcces() {
        accorder(USAGER, CAPITALE, new PorteeConsentement(true, true, true));
        ouvrirUnEpisode(USAGER);

        assertThat(consulter.executer(proche())).singleElement().satisfies(acces -> {
            assertThat(acces.usager()).isEqualTo(USAGER.toString());
            assertThat(acces.etablissement()).isEqualTo("SQ-CN");
            assertThat(acces.typeDeLien()).as("la valeur du référentiel, non un code")
                    .isEqualTo(TypesDeBeneficiaireDEssai.PROCHE_AIDANT.valeur().toString());
            assertThat(acces.libelleLien()).isEqualTo("Proche aidant");
            assertThat(acces.peutSaisir()).isTrue();
            assertThat(acces.recoitDesNotifications()).isTrue();
            assertThat(acces.suiviOuvert()).isTrue();
            assertThat(acces.codeProtocole()).isEqualTo("MPOC-STD");
            assertThat(acces.consentementDepuis()).isEqualTo(MAINTENANT.minus(Duration.ofDays(2)));
        });
    }

    private void inscrire(IdentifiantUsager usager, IdentifiantEtablissement etablissement, String nom,
                          String prenom) {
        usagers.enregistrer(Usager.reconstituer(usager, etablissement,
                new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), nom, prenom,
                        LocalDate.of(1948, 5, 31), null, null),
                SourceUsager.SAISIE_MANUELLE, MAINTENANT, "agent.inscription", MAINTENANT));
    }

    @Test
    @DisplayName("la personne est nommée comme sa fiche, non par l'identifiant de son dossier (US-610)")
    void personneNommee() {
        // Sur la démonstration, l'application proposait « Continuer avec 11111111-… » : un proche ne choisit
        // pas une personne par trente-six caractères. Les fiches sont lues en une fois pour toute la liste.
        accorder(USAGER, CAPITALE, new PorteeConsentement(true, false, false));
        accorder(AUTRE_USAGER, CAPITALE, new PorteeConsentement(true, false, false));
        inscrire(USAGER, CAPITALE, "Tremblay", "Louise");
        inscrire(AUTRE_USAGER, CAPITALE, "Gagnon", "Rita");

        assertThat(consulter.executer(proche()))
                .extracting(ConsulterMesAcces.UsagerAccessible::nomUsager)
                .containsExactly("Tremblay, Louise", "Gagnon, Rita");
        assertThat(usagers.interrogationsParIdentifiants).as("une seule lecture des fiches").isEqualTo(1);
    }

    @Test
    @DisplayName("une fiche illisible laisse le nom vide, sans en inventer; sans accès, aucune fiche n'est lue")
    void ficheIllisible() {
        // La fiche d'un autre établissement n'est pas lue : le nom reste vide, l'accès demeure.
        accorder(USAGER, CAPITALE, new PorteeConsentement(true, false, false));
        inscrire(USAGER, ABITIBI, "Tremblay", "Louise");

        assertThat(consulter.executer(proche())).singleElement()
                .satisfies(acces -> assertThat(acces.nomUsager()).isNull());

        DepotsEnMemoire.Usagers vides = new DepotsEnMemoire.Usagers();
        ConsulterMesAcces sansConsentement = new ConsulterMesAcces(
                new ConsulterMesAcces.Sources(new DepotsEnMemoire.Consentements(), episodes, vides),
                new ReferentielsDEssai().consultation(), Clock.fixed(MAINTENANT, ZoneOffset.UTC));
        assertThat(sansConsentement.executer(proche())).isEmpty();
        assertThat(vides.interrogationsParIdentifiants).as("rien à nommer, rien à lire").isZero();
    }

    @Test
    @DisplayName("la portée du consentement se lit telle qu'elle a été accordée")
    void porteeFidele() {
        // Annoncer une saisie qu'on n'a pas ferait buter le proche sur un refus au moment le plus
        // mauvais : devant la personne, avec une mesure à reporter.
        accorder(USAGER, CAPITALE, new PorteeConsentement(true, false, false));

        assertThat(consulter.executer(proche())).singleElement().satisfies(acces -> {
            assertThat(acces.peutSaisir()).isFalse();
            assertThat(acces.recoitDesNotifications()).isFalse();
        });
    }

    @Test
    @DisplayName("un consentement révoqué ne figure plus parmi les accès courants")
    void consentementRevoque() {
        /*
         * Il reste au dossier pour la traçabilité — c'est ce qui permet de dire qui a eu accès et
         * quand. Mais l'afficher ici ferait croire à un droit qu'on n'a plus.
         */
        Consentement consentement = accorder(USAGER, CAPITALE,
                new PorteeConsentement(true, true, true));
        consentement.revoquer("Retrait demandé", MAINTENANT.minus(Duration.ofDays(1)));
        consentements.enregistrer(consentement);

        assertThat(consulter.executer(proche())).isEmpty();
    }

    @Test
    @DisplayName("sans suivi ouvert, aucun protocole n'est annoncé")
    void sansSuiviOuvert() {
        // Un consentement survit à la clôture de l'épisode. Afficher le protocole terminé
        // laisserait croire à une surveillance qui n'a plus lieu.
        accorder(USAGER, CAPITALE, new PorteeConsentement(true, false, false));

        assertThat(consulter.executer(proche())).singleElement().satisfies(acces -> {
            assertThat(acces.suiviOuvert()).isFalse();
            assertThat(acces.codeProtocole()).isNull();
        });
    }

    @Test
    @DisplayName("un consentement d'un autre établissement ne figure pas dans la liste")
    void autreEtablissement() {
        accorder(USAGER, ABITIBI, new PorteeConsentement(true, true, true));

        assertThat(consulter.executer(proche())).isEmpty();
    }

    @Test
    @DisplayName("les accès se lisent dans un ordre stable")
    void ordreStable() {
        // Une liste qui change d'ordre à chaque affichage empêche de retrouver la personne qu'on
        // cherchait — et c'est l'écran d'entrée du proche aidant.
        accorder(AUTRE_USAGER, CAPITALE, new PorteeConsentement(true, false, false));
        accorder(USAGER, CAPITALE, new PorteeConsentement(true, false, false));

        assertThat(consulter.executer(proche()))
                .extracting(ConsulterMesAcces.UsagerAccessible::usager)
                .isSorted();
    }

    @Test
    @DisplayName("cet espace est celui des tiers : l'équipe dispose de la cohorte")
    void reserveAuxTiers() {
        accorder(USAGER, CAPITALE, new PorteeConsentement(true, true, true));

        for (Role role : List.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_USAGER,
                Role.ROLE_TS_PILOTAGE)) {
            assertThatThrownBy(() -> consulter.executer(new ContexteAutorisation("qui", CAPITALE,
                    Set.of(), EnumSet.of(role))))
                    .as("refusé pour %s", role)
                    .isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("proches aidants");
        }
        assertThat(consulter.executer(new ContexteAutorisation("rpa.1", CAPITALE, Set.of(),
                EnumSet.of(Role.ROLE_TS_MILIEU_VIE))))
                .as("le personnel d'un milieu de vie a le même espace")
                .isEmpty();
    }
}
