package ca.vinaitsolution.telesoin.application.consentement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.ConsentementsParFinaliteDEssai;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementManquant;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * L'octroi et le retrait d'un accès au dossier par un tiers.
 *
 * <p>Ce qui décide ici : <strong>l'usager peut toujours retirer</strong>. Un consentement qui ne se
 * retire que par l'équipe n'en est pas un — c'est une autorisation administrative, et l'usager qui
 * change d'avis devrait appeler quelqu'un pour être entendu.
 *
 * <p>Symétriquement, l'octroi appartient à l'équipe : elle recueille le consentement, en atteste, et
 * son identité reste au dossier. C'est cette signature qui rend le consentement opposable.
 */
@DisplayName("Consentements de tiers")
class GererConsentementsTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement ABITIBI =
            IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");

    private DepotsEnMemoire.Consentements consentements;
    private ReferentielsDEssai referentiels;
    private GererConsentements gerer;
    private ConsentementsParFinalite parFinalite;

    @BeforeEach
    void preparer() {
        parFinalite = ConsentementsParFinaliteDEssai.toutAdmis();
        consentements = new DepotsEnMemoire.Consentements();
        referentiels = new ReferentielsDEssai();
        gerer = new GererConsentements(consentements, referentiels.consultation(),
                (etablissement, usager, traitement) -> parFinalite.verifier(etablissement, usager, traitement),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC));
    }

    private ContexteAutorisation contexte(String identifiant, IdentifiantEtablissement etablissement,
                                          Role... roles) {
        return new ContexteAutorisation(identifiant, etablissement, Set.of(),
                roles.length == 0 ? EnumSet.noneOf(Role.class) : EnumSet.copyOf(List.of(roles)));
    }

    private ContexteAutorisation intervenante() {
        return contexte("inf.tremblay", CAPITALE, Role.ROLE_TS_INTERVENANT);
    }

    private UUID accorder() {
        return gerer.accorder(intervenante(), new GererConsentements.CommandeOctroi(USAGER,
                "proche.1", TypesDeBeneficiaireDEssai.PROCHE_AIDANT.valeur(),
                new PorteeConsentement(true, true, false)));
    }

    private UUID accorderSous(UUID type) {
        return gerer.accorder(intervenante(), new GererConsentements.CommandeOctroi(USAGER,
                "proche.2", type, new PorteeConsentement(true, false, false)));
    }

    private GererConsentements.VueConsentement seul() {
        return gerer.lister(intervenante(), USAGER).getFirst();
    }

    @Test
    @DisplayName("16.18 : ouvrir le dossier à un milieu de vie exige le consentement au partage avec les partenaires")
    void milieuDeVieSansFinalite() {
        parFinalite = ConsentementsParFinaliteDEssai.refuse(TraitementSoumisAuConsentement.PARTENAIRES, USAGER);

        assertThatThrownBy(() -> accorderSous(TypesDeBeneficiaireDEssai.PERSONNEL_MILIEU_VIE.valeur()))
                .isInstanceOf(ConsentementManquant.class)
                .hasMessageContaining("l'accès d'un partenaire du réseau au dossier");
        assertThat(consentements.deLUsager(intervenante(), USAGER)).isEmpty();

        accorderSous(TypesDeBeneficiaireDEssai.PROCHE_AIDANT.valeur());
        assertThat(seul().typeBeneficiaire()).as("un proche aidant n'est pas un partenaire").isEqualTo("Proche aidant");
    }

    @Test
    @DisplayName("un consentement s'accorde, porte sa signature, et se relit tel quel")
    void accorderUnConsentement() {
        UUID identifiant = accorder();

        GererConsentements.VueConsentement vue = seul();
        assertThat(vue.identifiant()).isEqualTo(identifiant.toString());
        assertThat(vue.beneficiaire()).isEqualTo("proche.1");
        assertThat(vue.typeBeneficiaire()).as("le libellé de la valeur du référentiel").isEqualTo("Proche aidant");
        assertThat(vue.consultationMesures()).isTrue();
        assertThat(vue.saisieMesures()).isTrue();
        assertThat(vue.receptionNotifications()).isFalse();
        assertThat(vue.accordeA()).isEqualTo(MAINTENANT);
        assertThat(vue.recueilliPar())
                .as("c'est cette signature qui rend le consentement opposable")
                .isEqualTo("inf.tremblay");
        assertThat(vue.actif()).isTrue();
        assertThat(vue.revoqueA()).isNull();
    }

    @Test
    @DisplayName("l'établissement vient du contexte, jamais de la demande")
    void etablissementImpose() {
        accorder();

        assertThat(gerer.lister(contexte("inf.abitibi", ABITIBI, Role.ROLE_TS_INTERVENANT), USAGER))
                .as("un consentement de la Capitale n'existe pas pour l'Abitibi")
                .isEmpty();
    }

    @Test
    @DisplayName("l'usager concerné retire lui-même l'accès qu'il a accordé")
    void lUsagerRevoque() {
        /*
         * Un consentement qui ne se retire que par l'équipe n'en est pas un : l'usager qui change
         * d'avis devrait appeler quelqu'un pour être entendu, et le retrait dépendrait de la
         * disponibilité d'un tiers.
         */
        UUID identifiant = accorder();

        gerer.revoquer(contexte(USAGER.toString(), CAPITALE, Role.ROLE_TS_USAGER), identifiant,
                "Je préfère garder cela pour moi");

        GererConsentements.VueConsentement vue = seul();
        assertThat(vue.actif()).isFalse();
        assertThat(vue.revoqueA()).isEqualTo(MAINTENANT);
        assertThat(vue.motifRevocation()).isEqualTo("Je préfère garder cela pour moi");
    }

    @Test
    @DisplayName("l'équipe retire aussi : elle constate qu'un proche n'accompagne plus")
    void lEquipeRevoque() {
        UUID identifiant = accorder();

        gerer.revoquer(contexte("agent.inscription", CAPITALE, Role.ROLE_TS_INSCRIPTION),
                identifiant, "Le proche ne visite plus");

        assertThat(seul().actif()).isFalse();
    }

    @Test
    @DisplayName("un autre usager ne retire pas le consentement de quelqu'un d'autre")
    void unAutreUsagerNeRevoquePas() {
        UUID identifiant = accorder();
        ContexteAutorisation autreUsager = contexte(
                "22222222-2222-4222-8222-222222222222", CAPITALE, Role.ROLE_TS_USAGER);

        assertThatThrownBy(() -> gerer.revoquer(autreUsager, identifiant, "Motif"))
                .isInstanceOf(AccesRefuse.class)
                .hasMessageContaining("l'usager concerné");
    }

    @Test
    @DisplayName("le bénéficiaire lui-même ne prolonge ni ne retire son propre accès")
    void leBeneficiaireNAgitPas() {
        // Lui donner la main sur le consentement reviendrait à lui laisser décider de son propre
        // droit d'accès au dossier de quelqu'un d'autre.
        UUID identifiant = accorder();

        assertThatThrownBy(() -> gerer.revoquer(
                contexte("proche.1", CAPITALE, Role.ROLE_TS_PROCHE), identifiant, "Motif"))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("un consentement inconnu est introuvable")
    void consentementInconnu() {
        assertThatThrownBy(() -> gerer.revoquer(intervenante(), UUID.randomUUID(), "Motif"))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("l'octroi appartient à l'équipe ; la liste s'ouvre aussi au pilotage")
    void habilitations() {
        assertThatThrownBy(() -> gerer.accorder(
                contexte("pilote.clinique", CAPITALE, Role.ROLE_TS_PILOTAGE),
                new GererConsentements.CommandeOctroi(USAGER, "proche.1",
                        TypesDeBeneficiaireDEssai.PROCHE_AIDANT.valeur(), new PorteeConsentement(true, false, false))))
                .as("le pilotage ne rencontre pas les usagers : il ne recueille aucun consentement")
                .isInstanceOf(AccesRefuse.class);

        accorder();
        for (Role role : List.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INSCRIPTION)) {
            assertThat(gerer.lister(contexte("qui", CAPITALE, role), USAGER))
                    .as("liste pour %s", role).hasSize(1);
        }
        assertThatThrownBy(() -> gerer.lister(contexte("curieux", CAPITALE), USAGER))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> gerer.accorder(contexte("curieux", CAPITALE),
                new GererConsentements.CommandeOctroi(USAGER, "proche.1",
                        TypesDeBeneficiaireDEssai.PROCHE_AIDANT.valeur(), new PorteeConsentement(true, false, false))))
                .isInstanceOf(AccesRefuse.class);
    }

    @Test
    @DisplayName("un type créé par l'établissement s'accorde et se relit sous son libellé (FONC-T03)")
    void typeCreeParLEtablissement() {
        UUID mandataire = referentiels.ajouter(CAPITALE, Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE,
                "MANDATAIRE", "Mandataire en cas d'inaptitude", Map.of());

        accorderSous(mandataire);

        assertThat(gerer.lister(intervenante(), USAGER))
                .extracting(GererConsentements.VueConsentement::typeBeneficiaire)
                .containsExactly("Mandataire en cas d'inaptitude");
    }

    @Test
    @DisplayName("un type désactivé ne s'accorde plus; un consentement déjà accordé sous lui le garde")
    void typeDesactive() {
        accorder();
        referentiels.desactiver(CAPITALE, Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE,
                TypesDeBeneficiaireDEssai.PROCHE_AIDANT.valeur());

        assertThatThrownBy(() -> accorderSous(TypesDeBeneficiaireDEssai.PROCHE_AIDANT.valeur()))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("désactivée");
        assertThat(seul().typeBeneficiaire()).as("l'historique dit ce qui a été accordé").isEqualTo("Proche aidant");
    }

    @Test
    @DisplayName("un type absent de la demande ou inconnu de l'établissement est refusé, après le contrôle d'accès")
    void typeAbsentOuInconnu() {
        assertThatThrownBy(() -> accorderSous(null))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("type-de-beneficiaire");
        assertThatThrownBy(() -> accorderSous(UUID.randomUUID()))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> gerer.accorder(contexte("curieux", CAPITALE),
                new GererConsentements.CommandeOctroi(USAGER, "proche.1", UUID.randomUUID(),
                        new PorteeConsentement(true, false, false))))
                .as("un refus d'accès ne dit rien des types de l'établissement")
                .isInstanceOf(AccesRefuse.class);
        assertThat(consentements.deLUsager(intervenante(), USAGER)).isEmpty();
    }
}
