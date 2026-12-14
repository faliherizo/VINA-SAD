package ca.vinaitsolution.telesoin.application.identite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FederationEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.LiaisonsPrepareesEnMemoire;
import ca.vinaitsolution.telesoin.application.identite.PreparerLesLiaisonsInstitutionnelles.Demande;
import ca.vinaitsolution.telesoin.application.identite.PreparerLesLiaisonsInstitutionnelles.VueLiaisonDuCompte;
import ca.vinaitsolution.telesoin.application.identite.PreparerLesLiaisonsInstitutionnelles.VueLiaisonPreparee;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.IssueDeLiaisonPreparee;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonInstitutionnelle;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonPrepareeImpossible;
import ca.vinaitsolution.telesoin.domain.identite.LocataireEntra;
import ca.vinaitsolution.telesoin.domain.identite.MethodeDAuthentificationDuClient;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.identite.SujetInstitutionnel;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Liaison institutionnelle préparée par l'administration (ADR-0261; critères 18.1, 18.8, 18.12)")
class PreparerLesLiaisonsInstitutionnellesTest {

    private static final IdentifiantEtablissement SQ_AT = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final IdentifiantEtablissement SQ_CN = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-12-13T14:00:00Z");
    private static final String TID = "5a9b0c1d-2e3f-4a5b-8c6d-7e8f9a0b1c2d";
    private static final String EMETTEUR = "https://login.microsoftonline.com/" + TID + "/v2.0";
    private static final String OID = "11111111-1111-4111-8111-111111111111";
    private static final ContexteAutorisation ADMINISTRATION = new ContexteAutorisation("adm.abitibi", SQ_AT,
            Set.of(), EnumSet.of(Role.ROLE_TS_ADMINISTRATION));

    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes();
    private final FederationEnMemoire federation = new FederationEnMemoire();
    private final LiaisonsPrepareesEnMemoire preparees = new LiaisonsPrepareesEnMemoire();
    private final AtomicLong tirage = new AtomicLong();
    private Instant maintenant = MAINTENANT;
    private PreparerLesLiaisonsInstitutionnelles preparer;

    @BeforeEach
    void installer() {
        comptes.avec(compte("inf.tremblay.at", SQ_AT)).avec(compte("inf.cote.at", SQ_AT))
                .avec(compte("inf.tremblay", SQ_CN));
        federation.enregistrer(configuration(SQ_AT, EMETTEUR + "/"));
        preparer = new PreparerLesLiaisonsInstitutionnelles(new PreparerLesLiaisonsInstitutionnelles.Depots(preparees,
                federation, comptes, federation), etablissement -> Duration.ofDays(30),
                () -> new UUID(7, tirage.incrementAndGet()), new Clock() {
                    @Override
                    public java.time.ZoneId getZone() {
                        return ZoneOffset.UTC;
                    }

                    @Override
                    public Clock withZone(java.time.ZoneId zone) {
                        return this;
                    }

                    @Override
                    public Instant instant() {
                        return maintenant;
                    }
                });
    }

    private static CompteUtilisateur compte(String identifiant, IdentifiantEtablissement etablissement) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, etablissement, identifiant,
                Set.of(Role.ROLE_TS_INTERVENANT), "empreinte", false), Instant.EPOCH);
    }

    private static ConfigurationDeFederation configuration(IdentifiantEtablissement etablissement, String emetteur) {
        return new ConfigurationDeFederation(etablissement, "Entra ID de Santé Québec", URI.create(emetteur),
                "telesoin", new ReferenceDeSecret("env:OIDC"), "preferred_username", List.of(), null, false, true,
                "exploitant", MAINTENANT, MethodeDAuthentificationDuClient.CERTIFICAT, new LocataireEntra(TID), false);
    }

    @Test
    @DisplayName("préparée pour le fournisseur de l'établissement, signée, échue après la validité; montrée en attente")
    void preparee() {
        VueLiaisonPreparee vue = preparer.preparer(ADMINISTRATION, " INF.Tremblay.AT ", new Demande(OID.toUpperCase(),
                null));
        assertThat(vue).isEqualTo(new VueLiaisonPreparee("inf.tremblay.at", OID, null, "adm.abitibi", MAINTENANT,
                MAINTENANT.plus(Duration.ofDays(30))));
        assertThat(preparees.ouvertes(SQ_AT)).singleElement().satisfies(liaison -> {
            assertThat(liaison.attente().emetteur()).as("sans barre finale").isEqualTo(EMETTEUR);
            assertThat(liaison.attente().locataire()).isEqualTo(new LocataireEntra(TID));
        });
        assertThat(preparer.enAttente(ADMINISTRATION)).containsExactly(vue);
        VueLiaisonDuCompte etat = preparer.consulter(ADMINISTRATION, "inf.tremblay.at");
        assertThat(etat).isEqualTo(new VueLiaisonDuCompte("inf.tremblay.at", EMETTEUR, false, null, vue));
        maintenant = MAINTENANT.plus(Duration.ofDays(31));
        assertThat(preparer.enAttente(ADMINISTRATION)).as("échue, elle n'attend plus").isEmpty();
        assertThat(preparer.consulter(ADMINISTRATION, "inf.tremblay.at").preparee()).isNull();
    }

    @Test
    @DisplayName("révoquée, elle n'attend plus; une liaison échue est close au moment où une autre la remplace")
    void revoqueeEtRemplacee() {
        preparer.preparer(ADMINISTRATION, "inf.tremblay.at", new Demande(OID, null));
        preparer.revoquer(ADMINISTRATION, "inf.tremblay.at");
        assertThat(preparer.enAttente(ADMINISTRATION)).isEmpty();
        assertThatThrownBy(() -> preparer.revoquer(ADMINISTRATION, "inf.tremblay.at"))
                .isInstanceOf(RessourceIntrouvable.class).hasMessageContaining("Aucune liaison");

        preparer.preparer(ADMINISTRATION, "inf.tremblay.at", new Demande(null, "sub-tremblay"));
        maintenant = MAINTENANT.plus(Duration.ofDays(40));
        VueLiaisonPreparee nouvelle = preparer.preparer(ADMINISTRATION, "inf.tremblay.at", new Demande(OID, null));
        assertThat(preparer.enAttente(ADMINISTRATION)).containsExactly(nouvelle);
        assertThat(preparees.toutes()).extracting(liaison -> liaison.close().map(c -> c.issue()).orElse(null))
                .containsExactly(IssueDeLiaisonPreparee.REVOQUEE, IssueDeLiaisonPreparee.ECHUE, null);
    }

    @Test
    @DisplayName("refusée sans fournisseur déclaré, sans identité, ou avec un identifiant d'objet mal formé")
    void identiteAttendue() {
        assertThatThrownBy(() -> preparer.preparer(ADMINISTRATION, "inf.tremblay.at", new Demande("julie@sq", null)))
                .isInstanceOf(LiaisonPrepareeImpossible.class).hasMessageContaining("GUID");
        assertThatThrownBy(() -> preparer.preparer(ADMINISTRATION, "inf.tremblay.at", null))
                .isInstanceOf(LiaisonPrepareeImpossible.class).hasMessageContaining("Object ID");
        PreparerLesLiaisonsInstitutionnelles sansFournisseur = new PreparerLesLiaisonsInstitutionnelles(
                new PreparerLesLiaisonsInstitutionnelles.Depots(preparees, federation, comptes, new FederationEnMemoire()),
                etablissement -> Duration.ofDays(30), UUID::randomUUID, Clock.fixed(MAINTENANT, ZoneOffset.UTC));
        assertThatThrownBy(() -> sansFournisseur.preparer(ADMINISTRATION, "inf.tremblay.at", new Demande(OID, null)))
                .isInstanceOf(LiaisonPrepareeImpossible.class).hasMessageContaining("fournisseur");
        assertThat(sansFournisseur.consulter(ADMINISTRATION, "inf.tremblay.at"))
                .isEqualTo(new VueLiaisonDuCompte("inf.tremblay.at", null, false, null, null));
    }

    @Test
    @DisplayName("jamais par-dessus une liaison, ni avec une identité liée ou attendue pour un autre compte")
    void gardeFous() {
        federation.lier(new LiaisonInstitutionnelle(SQ_AT, new SujetInstitutionnel(EMETTEUR, "sub-cote"),
                "inf.cote.at", MAINTENANT.minusSeconds(60), TID, "22222222-2222-4222-8222-222222222222"));
        assertThat(preparer.consulter(ADMINISTRATION, "inf.cote.at"))
                .isEqualTo(new VueLiaisonDuCompte("inf.cote.at", EMETTEUR, true, MAINTENANT.minusSeconds(60), null));
        assertThatThrownBy(() -> preparer.preparer(ADMINISTRATION, "inf.cote.at", new Demande(OID, null)))
                .isInstanceOf(LiaisonPrepareeImpossible.class).hasMessageContaining("déjà lié");
        assertThatThrownBy(() -> preparer.preparer(ADMINISTRATION, "inf.tremblay.at",
                new Demande("22222222-2222-4222-8222-222222222222", null)))
                .isInstanceOf(LiaisonPrepareeImpossible.class).hasMessageContaining("ouvre déjà");
        assertThatThrownBy(() -> preparer.preparer(ADMINISTRATION, "inf.tremblay.at", new Demande(null, "sub-cote")))
                .isInstanceOf(LiaisonPrepareeImpossible.class).hasMessageContaining("ouvre déjà");

        comptes.avec(compte("inf.lavoie.at", SQ_AT));
        preparer.preparer(ADMINISTRATION, "inf.tremblay.at", new Demande(OID, null));
        assertThatThrownBy(() -> preparer.preparer(ADMINISTRATION, "inf.lavoie.at", new Demande(OID, null)))
                .isInstanceOf(LiaisonPrepareeImpossible.class).hasMessageContaining("déjà attendue");
        assertThatThrownBy(() -> preparer.preparer(ADMINISTRATION, "inf.tremblay.at",
                new Demande("33333333-3333-4333-8333-333333333333", null)))
                .isInstanceOf(LiaisonPrepareeImpossible.class).hasMessageContaining("révoquez-la");
    }

    @Test
    @DisplayName("cloisonnée : le compte d'un autre établissement est introuvable, comme un compte inexistant")
    void cloisonnement() {
        assertThatThrownBy(() -> preparer.preparer(ADMINISTRATION, "inf.tremblay", new Demande(OID, null)))
                .isInstanceOf(RessourceIntrouvable.class).hasMessage("Compte introuvable.");
        assertThatThrownBy(() -> preparer.consulter(ADMINISTRATION, null)).isInstanceOf(RessourceIntrouvable.class);
        assertThatThrownBy(() -> preparer.revoquer(ADMINISTRATION, "inexistant"))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("refus par défaut : sans la permission d'administrer les comptes, rien ne se lit ni ne se prépare")
    void permission() {
        ContexteAutorisation intervenant = new ContexteAutorisation("inf.cote.at", SQ_AT, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
        assertThatThrownBy(() -> preparer.enAttente(intervenant)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> preparer.consulter(intervenant, "inf.tremblay.at")).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> preparer.preparer(intervenant, "inf.tremblay.at", new Demande(OID, null)))
                .isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> preparer.revoquer(intervenant, "inf.tremblay.at")).isInstanceOf(AccesRefuse.class);
        assertThat(preparees.toutes()).isEmpty();
    }
}
