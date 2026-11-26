package ca.vinaitsolution.telesoin.application.consentement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.consentement.GererLesConsentementsParFinalite.Declaration;
import ca.vinaitsolution.telesoin.application.consentement.GererLesConsentementsParFinalite.VueFinalite;
import ca.vinaitsolution.telesoin.application.doubles.DeclarationsDeConsentementEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementManquant;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement.Nature;
import ca.vinaitsolution.telesoin.domain.consentement.FinaliteDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Consigner et relire les consentements par finalité, et ce qu'en concluent les traitements
 * (critère 16.18, ADR-0028).
 */
@DisplayName("Consentements par finalité")
class GererLesConsentementsParFinaliteTest {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGER = IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private ReferentielsDEssai referentiels;
    private DeclarationsDeConsentementEnMemoire declarations;
    private DepotsEnMemoire.Usagers usagers;
    private Clock horloge;
    private GererLesConsentementsParFinalite gerer;
    private VerifierLesConsentementsParFinalite verifier;

    @BeforeEach
    void preparer() {
        referentiels = new ReferentielsDEssai();
        declarations = new DeclarationsDeConsentementEnMemoire();
        usagers = new DepotsEnMemoire.Usagers();
        usagers.enregistrer(Usager.reconstituer(USAGER, CAPITALE,
                new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), "Tremblay", "Louise",
                        LocalDate.of(1948, 5, 31), null, null),
                SourceUsager.SAISIE_MANUELLE, MAINTENANT.minus(Duration.ofDays(60)), "agent", null));
        horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
        AtomicLong compteur = new AtomicLong();
        gerer = new GererLesConsentementsParFinalite(declarations, usagers, referentiels.consultation(),
                Clock.offset(horloge, Duration.ZERO), () -> new UUID(0xC0, compteur.incrementAndGet()));
        verifier = new VerifierLesConsentementsParFinalite(declarations, referentiels.consultation());
    }

    private static ContexteAutorisation en(Role role) {
        return new ContexteAutorisation("inf.tremblay", CAPITALE, Set.of(), EnumSet.of(role));
    }

    private UUID finalite(String code) {
        return referentiels.valeur(CAPITALE, FinaliteDeConsentement.REFERENTIEL, code);
    }

    private UUID verbal() {
        return referentiels.valeur(CAPITALE, FinaliteDeConsentement.REFERENTIEL_DU_MOYEN, "VERBAL_EN_PERSONNE");
    }

    private UUID declarer(String finalite, Nature nature, String version) {
        return gerer.declarer(en(Role.ROLE_TS_INTERVENANT), USAGER,
                new Declaration(finalite(finalite), nature, verbal(), version, null));
    }

    private VueFinalite vue(String libelle) {
        return gerer.consulter(en(Role.ROLE_TS_PILOTAGE), USAGER).stream()
                .filter(vue -> vue.libelle().equals(libelle)).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("un accord se consigne avec sa preuve : instant, personne, moyen, version du texte")
    void accord() {
        UUID identifiant = gerer.declarer(en(Role.ROLE_TS_INSCRIPTION), USAGER, new Declaration(
                finalite("OBJETS_CONNECTES"), Nature.ACCORD, verbal(), " F-12 v3 ", "Accepte la balance"));

        VueFinalite objets = vue("Objets connectés");
        assertThat(identifiant).isEqualTo(new UUID(0xC0, 1));
        assertThat(objets.etat()).isEqualTo("ACCORDE");
        assertThat(objets.admis()).isTrue();
        assertThat(objets.traitement()).isEqualTo("OBJETS_CONNECTES");
        assertThat(objets.traitementEnClair()).isEqualTo("la collecte de mesures par un objet connecté");
        assertThat(objets.consentementExige()).isFalse();
        assertThat(objets.active()).isTrue();
        assertThat(objets.historique()).singleElement().satisfies(ligne -> {
            assertThat(ligne.identifiant()).isEqualTo(identifiant.toString());
            assertThat(ligne.rang()).isOne();
            assertThat(ligne.nature()).isEqualTo("ACCORD");
            assertThat(ligne.survenueA()).isEqualTo(MAINTENANT);
            assertThat(ligne.recueilliPar()).isEqualTo("inf.tremblay");
            assertThat(ligne.moyen()).isEqualTo("Verbalement, en personne");
            assertThat(ligne.versionDuTexte()).isEqualTo("F-12 v3");
            assertThat(ligne.motif()).isEqualTo("Accepte la balance");
        });
    }

    private static ContexteAutorisation lUsager(IdentifiantUsager qui) {
        return new ContexteAutorisation(qui.toString(), CAPITALE, Set.of(), EnumSet.of(Role.ROLE_TS_USAGER));
    }

    @Test
    @DisplayName("US-472 : l'usager consigne puis révoque lui-même, depuis son espace; moyen et texte fixés par le serveur")
    void parLUsagerLuiMeme() {
        referentiels.ajouter(CAPITALE, FinaliteDeConsentement.REFERENTIEL_DU_MOYEN,
                GererLesConsentementsParFinalite.MOYEN_DE_L_ESPACE, Map.of());

        gerer.declarerPourSoi(lUsager(USAGER), USAGER, finalite("RECHERCHE"), Nature.ACCORD, null);
        gerer.declarerPourSoi(lUsager(USAGER), USAGER, finalite("RECHERCHE"), Nature.REVOCATION, "Je change d'avis");

        VueFinalite recherche = gerer.consulterPourSoi(lUsager(USAGER), USAGER).stream()
                .filter(vue -> vue.traitement().equals("RECHERCHE")).findFirst().orElseThrow();
        assertThat(recherche.etat()).isEqualTo("REVOQUE");
        assertThat(recherche.historique()).extracting(GererLesConsentementsParFinalite.VueDeclaration::recueilliPar)
                .containsOnly(USAGER.toString());
        assertThat(recherche.historique()).extracting(GererLesConsentementsParFinalite.VueDeclaration::moyen)
                .containsOnly(GererLesConsentementsParFinalite.MOYEN_DE_L_ESPACE);
        assertThat(recherche.historique()).extracting(GererLesConsentementsParFinalite.VueDeclaration::versionDuTexte)
                .containsExactly(null, GererLesConsentementsParFinalite.TEXTE_DE_L_ESPACE);
    }

    @Test
    @DisplayName("US-472 : nul ne se prononce depuis l'espace pour un autre, ni l'équipe par cette voie")
    void seulementPourSoi() {
        IdentifiantUsager autre = IdentifiantUsager.de("22222222-2222-4222-8222-222222222222");
        UUID recherche = finalite("RECHERCHE");

        assertThatThrownBy(() -> gerer.declarerPourSoi(lUsager(autre), USAGER, recherche, Nature.ACCORD, null))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.consulterPourSoi(en(Role.ROLE_TS_INTERVENANT), USAGER))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.declarerPourSoi(lUsager(USAGER), USAGER, recherche, null, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("accord, d'un refus");
    }

    @Test
    @DisplayName("US-472 : sans moyen « espace de l'usager » à l'établissement, la déclaration est refusée en le disant")
    void sansMoyenDeLEspace() {
        assertThatThrownBy(() -> gerer.declarerPourSoi(lUsager(USAGER), USAGER, finalite("RECHERCHE"), Nature.REFUS,
                null)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("votre équipe de soins");
    }

    @Test
    @DisplayName("la révocation s'ajoute, datée, sans retirer l'accord; l'historique se lit du plus récent au plus ancien")
    void revocation() {
        declarer("OBJETS_CONNECTES", Nature.ACCORD, "v1");
        assertThat(verifier.admet(CAPITALE, USAGER, TraitementSoumisAuConsentement.OBJETS_CONNECTES)).isTrue();

        declarer("OBJETS_CONNECTES", Nature.REVOCATION, null);

        VueFinalite objets = vue("Objets connectés");
        assertThat(objets.etat()).isEqualTo("REVOQUE");
        assertThat(objets.admis()).isFalse();
        assertThat(objets.historique()).extracting(GererLesConsentementsParFinalite.VueDeclaration::nature)
                .containsExactly("REVOCATION", "ACCORD");
        assertThat(declarations.contenu).hasSize(2);
        assertThatThrownBy(() -> verifier.exiger(CAPITALE, USAGER, TraitementSoumisAuConsentement.OBJETS_CONNECTES))
                .isInstanceOf(ConsentementManquant.class)
                .hasMessage("L'usager a révoqué son consentement à la finalité « Objets connectés », qui encadre la "
                        + "collecte de mesures par un objet connecté : le traitement est refusé depuis.");
    }

    @Test
    @DisplayName("refus par défaut là où la finalité l'exige seulement : recherche refusée, communications admises")
    void refusParDefaut() {
        assertThat(verifier.verifier(CAPITALE, USAGER, TraitementSoumisAuConsentement.RECHERCHE).motif())
                .contains("« Recherche »", "exige le consentement", "aucun n'est consigné");
        assertThat(verifier.admet(CAPITALE, USAGER, TraitementSoumisAuConsentement.COMMUNICATIONS)).isTrue();

        declarer("RECHERCHE", Nature.ACCORD, "Protocole 2027-04");
        declarer("COMMUNICATIONS", Nature.REFUS, "Dépliant v2");

        assertThat(verifier.admet(CAPITALE, USAGER, TraitementSoumisAuConsentement.RECHERCHE)).isTrue();
        assertThat(verifier.verifier(CAPITALE, USAGER, TraitementSoumisAuConsentement.COMMUNICATIONS).motif())
                .contains("a refusé de consentir", "« Communications »");
        assertThat(vue("Recherche").consentementExige()).isTrue();
    }

    @Test
    @DisplayName("un traitement qu'aucune finalité active ne gouverne est admis sans lire les déclarations")
    void sansFinalite() {
        referentiels.desactiver(CAPITALE, FinaliteDeConsentement.REFERENTIEL, finalite("PORTAIL"));

        assertThat(verifier.admet(CAPITALE, USAGER, TraitementSoumisAuConsentement.PORTAIL)).isTrue();
        assertThat(declarations.lectures).isZero();
    }

    @Test
    @DisplayName("l'accord et le refus exigent la version du texte présenté; la nature est obligatoire")
    void exigences() {
        assertThatThrownBy(() -> declarer("OBJETS_CONNECTES", Nature.ACCORD, " "))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("version du texte");
        assertThatThrownBy(() -> declarer("OBJETS_CONNECTES", Nature.REVOCATION, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("rien à révoquer");
        assertThatThrownBy(() -> gerer.declarer(en(Role.ROLE_TS_INTERVENANT), USAGER,
                new Declaration(finalite("PORTAIL"), null, verbal(), "v1", null)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("accord, d'un refus ou d'une révocation");
        assertThatThrownBy(() -> gerer.declarer(en(Role.ROLE_TS_INTERVENANT), USAGER, null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> gerer.declarer(en(Role.ROLE_TS_INTERVENANT), USAGER,
                new Declaration(finalite("PORTAIL"), Nature.ACCORD, null, "v1", null)))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> gerer.declarer(en(Role.ROLE_TS_INTERVENANT), USAGER,
                new Declaration(null, Nature.REVOCATION, verbal(), null, null)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("finalité dont le consentement");
        assertThat(declarations.contenu).isEmpty();
    }

    @Test
    @DisplayName("une finalité désactivée ne se recueille plus, mais se révoque toujours, et son historique reste lisible")
    void finaliteDesactivee() {
        declarer("PARTENAIRES", Nature.ACCORD, "v1");
        referentiels.desactiver(CAPITALE, FinaliteDeConsentement.REFERENTIEL, finalite("PARTENAIRES"));

        assertThatThrownBy(() -> declarer("PARTENAIRES", Nature.ACCORD, "v2"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("désactivée");
        declarer("PARTENAIRES", Nature.REVOCATION, null);

        VueFinalite partenaires = vue("Partage avec les partenaires du réseau");
        assertThat(partenaires.active()).isFalse();
        assertThat(partenaires.historique()).hasSize(2);

        referentiels.desactiver(CAPITALE, FinaliteDeConsentement.REFERENTIEL, finalite("PORTAIL"));
        assertThat(gerer.consulter(en(Role.ROLE_TS_INTERVENANT), USAGER)).extracting(VueFinalite::libelle)
                .as("une finalité désactivée sans historique n'encombre pas l'écran")
                .doesNotContain("Portail de l'usager");
    }

    @Test
    @DisplayName("une finalité ajoutée par l'établissement sans traitement se consigne sans rien gouverner")
    void finaliteDeLEtablissement() {
        UUID infolettre = referentiels.ajouter(CAPITALE, FinaliteDeConsentement.REFERENTIEL, "INFOLETTRE",
                "Infolettre du CISSS", Map.of(FinaliteDeConsentement.ATTRIBUT_CONSENTEMENT_EXIGE, "true"));

        gerer.declarer(en(Role.ROLE_TS_INTERVENANT), USAGER,
                new Declaration(infolettre, Nature.REFUS, verbal(), "v1", null));

        VueFinalite vue = vue("Infolettre du CISSS");
        assertThat(vue.traitement()).isNull();
        assertThat(vue.traitementEnClair()).isNull();
        assertThat(vue.etat()).isEqualTo("REFUSE");
    }

    @Test
    @DisplayName("refus par défaut : le pilotage lit sans consigner, l'usager ne lit pas ici, l'usager inconnu n'existe pas")
    void autorisations() {
        assertThatThrownBy(() -> gerer.declarer(en(Role.ROLE_TS_PILOTAGE), USAGER,
                new Declaration(finalite("PORTAIL"), Nature.ACCORD, verbal(), "v1", null)))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.consulter(en(Role.ROLE_TS_USAGER), USAGER)).isInstanceOf(AccesRefuse.class);
        IdentifiantUsager inconnu = new IdentifiantUsager(UUID.randomUUID());
        assertThatThrownBy(() -> gerer.consulter(en(Role.ROLE_TS_INTERVENANT), inconnu))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> gerer.declarer(en(Role.ROLE_TS_INTERVENANT), inconnu,
                new Declaration(finalite("PORTAIL"), Nature.ACCORD, verbal(), "v1", null)))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThat(declarations.contenu).isEmpty();
        assertThat(List.of(gerer.consulter(en(Role.ROLE_TS_INSCRIPTION), USAGER).size())).containsExactly(5);
    }
}
