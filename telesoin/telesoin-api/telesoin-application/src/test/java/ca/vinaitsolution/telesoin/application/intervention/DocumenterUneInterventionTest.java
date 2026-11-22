package ca.vinaitsolution.telesoin.application.intervention;

import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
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
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les notes d'intervention consignées au dossier.
 *
 * <p>Une note ne se corrige pas : elle se <strong>rectifie</strong>. L'originale demeure lisible, et
 * la rectification la désigne. C'est l'exigence de tout dossier clinique — une note effacée ferait
 * disparaître ce que l'intervenante croyait au moment où elle a décidé, c'est-à-dire la seule chose
 * qu'une revue de dossier cherche à comprendre.
 *
 * <p>Une note sur un usager sans suivi ouvert n'appartiendrait à aucun épisode : elle
 * n'apparaîtrait dans aucun rapport, et serait en pratique perdue.
 */
@DisplayName("Notes d'intervention")
class DocumenterUneInterventionTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI =
            IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    private static final DocumenterUneIntervention.Rectification RECTIFICATION =
            new DocumenterUneIntervention.Rectification("Nouveau résumé", "Erreur de saisie");

    private DepotsEnMemoire.Interventions interventions;
    private DepotsEnMemoire.Episodes episodes;
    private DocumenterUneIntervention documenter;
    private ReferentielsDEssai referentiels;

    @BeforeEach
    void preparer() {
        interventions = new DepotsEnMemoire.Interventions();
        episodes = new DepotsEnMemoire.Episodes();
        referentiels = new ReferentielsDEssai();
        documenter = new DocumenterUneIntervention(new DocumenterUneIntervention.Sources(interventions, episodes,
                referentiels.consultation()), PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC)), Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private ContexteAutorisation contexte(IdentifiantEtablissement etablissement, Role... roles) {
        return new ContexteAutorisation("inf.tremblay", etablissement, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(List.of(roles)));
    }

    private ContexteAutorisation intervenante() {
        return contexte(CAPITALE, Role.ROLE_TS_INTERVENANT);
    }

    private void ouvrirUnEpisode() {
        episodes.enregistrer(EpisodeSuivi.activer(
                new OuvertureEpisode(USAGER, CAPITALE, "MPOC-STD", 1, null),
                MAINTENANT.minus(Duration.ofDays(10)), "pilote.clinique"));
    }

    private String consigner(String resume, int minutes) {
        return documenter.consigner(intervenante(), new DocumenterUneIntervention.CommandeNote(
                USAGER, appel(), resume, minutes, null, null));
    }

    private UUID appel() {
        return referentiels.typeDIntervention(CAPITALE, "APPEL_TELEPHONIQUE");
    }

    private List<DocumenterUneIntervention.VueNote> notes() {
        return documenter.notesDe(intervenante(), USAGER, Pagination.premiere()).elements();
    }

    @Test
    @DisplayName("une note se consigne et se relit avec son type, sa durée et son auteur")
    void consignerUneNote() {
        ouvrirUnEpisode();

        String identifiant = consigner("Appel de suivi ; usager rassuré.", 12);

        assertThat(notes()).singleElement().satisfies(vue -> {
            assertThat(vue.identifiant()).isEqualTo(identifiant);
            assertThat(vue.type()).isEqualTo(appel().toString());
            assertThat(vue.libelleType()).isEqualTo("Appel téléphonique");
            assertThat(vue.resume()).isEqualTo("Appel de suivi ; usager rassuré.");
            assertThat(vue.dureeMinutes()).isEqualTo(12);
            assertThat(vue.auteur()).isEqualTo("inf.tremblay");
            assertThat(vue.consigneeA()).isEqualTo(MAINTENANT);
            assertThat(vue.noteRectifiee()).isNull();
        });
    }

    @Test
    @DisplayName("sans instant de réalisation, la note est réputée faite au moment où on l'écrit")
    void realisationImplicite() {
        // C'est le cas courant : l'intervenante écrit en raccrochant. Exiger l'instant l'obligerait
        // à le saisir à chaque fois, et elle finirait par mettre n'importe quoi.
        ouvrirUnEpisode();

        consigner("Appel de suivi.", 12);

        assertThat(notes()).singleElement()
                .satisfies(vue -> assertThat(vue.realiseeA()).isEqualTo(MAINTENANT));
    }

    @Test
    @DisplayName("une rectification s'ajoute, l'originale demeure et est désignée")
    void rectifier() {
        /*
         * Effacer ferait disparaître ce que l'intervenante croyait au moment où elle a décidé —
         * c'est-à-dire la seule chose qu'une revue de dossier cherche à comprendre.
         */
        ouvrirUnEpisode();
        String originale = consigner("Usager joint, va bien.", 5);

        String rectification = documenter.rectifier(intervenante(), originale,
                new DocumenterUneIntervention.Rectification(
                        "Usager joint ; essoufflement signalé, visite planifiée.", "Essoufflement omis à la saisie"));

        assertThat(notes()).hasSize(2);
        assertThat(notes()).extracting(DocumenterUneIntervention.VueNote::identifiant)
                .contains(originale, rectification);
        assertThat(notes()).filteredOn(vue -> vue.identifiant().equals(rectification))
                .singleElement().satisfies(vue -> {
                    assertThat(vue.noteRectifiee()).isEqualTo(originale);
                    assertThat(vue.resume()).contains("essoufflement signalé");
                    assertThat(vue.motifRectification()).isEqualTo("Essoufflement omis à la saisie");
                });
        assertThat(notes()).filteredOn(vue -> vue.identifiant().equals(originale))
                .as("l'originale demeure intacte, sans motif puisqu'elle ne rectifie rien")
                .singleElement().satisfies(vue -> {
                    assertThat(vue.resume()).isEqualTo("Usager joint, va bien.");
                    assertThat(vue.motifRectification()).isNull();
                    assertThat(vue.noteRectifiee()).isNull();
                });
    }

    @Test
    @DisplayName("une rectification sans motif est refusée, et n'ajoute rien au dossier")
    void rectifierSansMotif() {
        ouvrirUnEpisode();
        String originale = consigner("Usager joint, va bien.", 5);

        for (String motif : new String[] {null, "  "}) {
            assertThatThrownBy(() -> documenter.rectifier(intervenante(), originale,
                    new DocumenterUneIntervention.Rectification("Correction", motif)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("motif est obligatoire");
        }
        assertThat(notes()).singleElement().satisfies(vue -> assertThat(vue.identifiant()).isEqualTo(originale));
    }

    @Test
    @DisplayName("sans suivi ouvert, la note ne serait rattachée à aucun épisode")
    void sansEpisodeOuvert() {
        assertThatThrownBy(() -> consigner("Appel de suivi.", 12))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("aucun épisode");
    }

    @Test
    @DisplayName("une note inconnue, ou d'un autre établissement, est introuvable")
    void noteIntrouvable() {
        ouvrirUnEpisode();
        String originale = consigner("Appel de suivi.", 12);

        assertThatThrownBy(() -> documenter.rectifier(intervenante(),
                UUID.randomUUID().toString(), RECTIFICATION))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> documenter.rectifier(
                contexte(ABITIBI, Role.ROLE_TS_INTERVENANT), originale, RECTIFICATION))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("la charge d'intervention agrège durée et usagers rejoints sur la période")
    void charge() {
        ouvrirUnEpisode();
        consigner("Premier appel.", 10);
        consigner("Second appel.", 20);

        assertThat(documenter.charge(intervenante(), 30)).satisfies(charge -> {
            assertThat(charge.nombreDeNotes()).isEqualTo(2);
            assertThat(charge.dureeTotale()).isEqualTo(Duration.ofMinutes(30));
            assertThat(charge.usagersRejoints())
                    .as("deux notes sur la même personne ne font qu'un usager rejoint")
                    .isEqualTo(1);
        });
    }

    @Test
    @DisplayName("un type désactivé ne se choisit plus, mais les notes qui le portent se relisent avec leur libellé")
    void typeDesactive() {
        ouvrirUnEpisode();
        consigner("Appel de suivi.", 12);

        referentiels.desactiver(CAPITALE, appel());

        assertThatThrownBy(() -> consigner("Nouvel appel.", 5))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("désactivée");
        assertThat(notes()).singleElement()
                .extracting(DocumenterUneIntervention.VueNote::libelleType)
                .isEqualTo("Appel téléphonique");
    }

    @Test
    @DisplayName("un type absent ou étranger au référentiel est refusé")
    void typeInconnu() {
        ouvrirUnEpisode();

        assertThatThrownBy(() -> documenter.consigner(intervenante(),
                new DocumenterUneIntervention.CommandeNote(USAGER, null, "Note", 5, null, null)))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> documenter.consigner(intervenante(),
                new DocumenterUneIntervention.CommandeNote(USAGER, UUID.randomUUID(), "Note", 5, null, null)))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThat(interventions.contenu).isEmpty();
    }

    @Test
    @DisplayName("consigner appartient à qui intervient ; lire s'ouvre aussi au pilotage")
    void habilitations() {
        ouvrirUnEpisode();
        ContexteAutorisation pilote = contexte(CAPITALE, Role.ROLE_TS_PILOTAGE);

        assertThatThrownBy(() -> documenter.consigner(pilote,
                new DocumenterUneIntervention.CommandeNote(USAGER,
                        appel(), "Note", 5, null, null)))
                .as("le pilotage règle les protocoles, il ne documente pas les soins")
                .isInstanceOf(AccesRefuse.class);

        consigner("Appel de suivi.", 12);
        assertThat(documenter.notesDe(pilote, USAGER, Pagination.premiere()).elements())
                .hasSize(1);
        assertThatThrownBy(() -> documenter.charge(contexte(CAPITALE, Role.ROLE_TS_EXTRACTION), 30))
                .as("l'adresse de la charge n'a jamais été ouverte à l'extraction : DYN-09 aligne la décision")
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("rectifier appartient à qui intervient, à personne d'autre")
    void rectificationRefusee() {
        ouvrirUnEpisode();
        String originale = consigner("Appel de suivi.", 12);

        assertThatThrownBy(() -> documenter.rectifier(
                contexte(CAPITALE, Role.ROLE_TS_PILOTAGE), originale, RECTIFICATION))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> documenter.rectifier(contexte(CAPITALE), originale, RECTIFICATION))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("sans aucun rôle, rien n'est lisible")
    void sansRole() {
        ouvrirUnEpisode();
        ContexteAutorisation sansDroit = contexte(CAPITALE);

        assertThatThrownBy(() -> documenter.notesDe(sansDroit, USAGER, Pagination.premiere()))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> documenter.charge(sansDroit, 30))
                .isInstanceOf(AccesRefuse.class);
    }

    private UUID soins() {
        return referentiels.valeur(CAPITALE, ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS");
    }

    private String consignerAuService(UUID service) {
        return documenter.consigner(intervenante(), new DocumenterUneIntervention.CommandeNote(
                USAGER, appel(), "Pansement refait.", 20, null, null, service));
    }

    @Test
    @DisplayName("une note se consigne au titre d'un service, relu avec son libellé; sans service, elle n'en a pas")
    void auTitreDUnService() {
        ouvrirUnEpisode();

        String auService = consignerAuService(soins());
        String sans = consigner("Appel de courtoisie.", 5);

        assertThat(notes()).filteredOn(vue -> vue.identifiant().equals(auService)).singleElement()
                .satisfies(vue -> assertThat(vue.service()).isEqualTo(
                        new DocumenterUneIntervention.VueService(soins().toString(), "Soins infirmiers")));
        assertThat(notes()).filteredOn(vue -> vue.identifiant().equals(sans)).singleElement()
                .satisfies(vue -> assertThat(vue.service()).isNull());
    }

    @Test
    @DisplayName("le service doit être une valeur active des services offerts de l'établissement")
    void serviceInconnuOuInactif() {
        ouvrirUnEpisode();

        assertThatThrownBy(() -> consignerAuService(appel())).isInstanceOf(RessourceIntrouvable.class)
                .hasMessageContaining("service-offert");
        assertThatThrownBy(() -> consignerAuService(UUID.randomUUID())).isInstanceOf(RessourceIntrouvable.class);
        referentiels.desactiver(CAPITALE, ReferentielsDeLOrganisation.SERVICE_OFFERT, soins());
        assertThatThrownBy(() -> consignerAuService(soins())).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("Soins infirmiers");
        assertThat(notes()).isEmpty();
    }

    @Test
    @DisplayName("une rectification garde le service de la note qu'elle corrige")
    void rectificationAuService() {
        ouvrirUnEpisode();
        String originale = consignerAuService(soins());

        String rectification = documenter.rectifier(intervenante(), originale, RECTIFICATION);

        assertThat(notes()).filteredOn(vue -> vue.identifiant().equals(rectification)).singleElement()
                .satisfies(vue -> assertThat(vue.service().libelle()).isEqualTo("Soins infirmiers"));
    }
}
