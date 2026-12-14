package ca.vinaitsolution.telesoin.application.bdd.identite;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FederationEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.LiaisonsPrepareesEnMemoire;
import ca.vinaitsolution.telesoin.application.identite.PreparerLesLiaisonsInstitutionnelles;
import ca.vinaitsolution.telesoin.application.identite.PreparerLesLiaisonsInstitutionnelles.Demande;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteAttestee;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonInstitutionnelle;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonPreparee;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonPrepareeImpossible;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonsPreparees;
import ca.vinaitsolution.telesoin.domain.identite.LocataireEntra;
import ca.vinaitsolution.telesoin.domain.identite.MethodeDAuthentificationDuClient;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.identite.SujetInstitutionnel;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Liaison institutionnelle préparée par l'administration » (US-629, suite; ADR-0261; CE-01 à CE-07).
 *
 * <p>La connexion est ici la décision du domaine que {@code SeConnecterParFederation} prend à la première connexion :
 * la liaison ouverte que le jeton atteste désigne le compte, puis se clôt. Le parcours complet est éprouvé par
 * {@code SeConnecterParFederationTest} et sur base réelle.
 */
public class EtapesDeLaLiaisonPreparee {

    private static final IdentifiantEtablissement ABITIBI = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final Instant DEBUT = Instant.parse("2026-12-13T14:00:00Z");
    private static final String TID = "5a9b0c1d-2e3f-4a5b-8c6d-7e8f9a0b1c2d";
    private static final String EMETTEUR = "https://login.microsoftonline.com/" + TID + "/v2.0";
    private static final ContexteAutorisation ADMINISTRATION = new ContexteAutorisation("adm.abitibi", ABITIBI,
            Set.of(), EnumSet.of(Role.ROLE_TS_ADMINISTRATION));

    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes()
            .avec(compte("inf.tremblay.at", ABITIBI)).avec(compte("inf.cote.at", ABITIBI))
            .avec(compte("inf.tremblay", CAPITALE));
    private final FederationEnMemoire federation = new FederationEnMemoire();
    private final LiaisonsPrepareesEnMemoire preparees = new LiaisonsPrepareesEnMemoire();
    private Instant maintenant = DEBUT;
    private final PreparerLesLiaisonsInstitutionnelles preparer = new PreparerLesLiaisonsInstitutionnelles(
            new PreparerLesLiaisonsInstitutionnelles.Depots(preparees, federation, comptes, federation),
            etablissement -> Duration.ofDays(30), UUID::randomUUID, new Horloge());
    private Optional<String> designe = Optional.empty();
    private Throwable refus;

    /** L'horloge que les scénarios font avancer. */
    private final class Horloge extends Clock {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return maintenant;
        }
    }

    private static CompteUtilisateur compte(String identifiant, IdentifiantEtablissement etablissement) {
        return CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, etablissement, identifiant,
                Set.of(Role.ROLE_TS_INTERVENANT), "empreinte", false), Instant.EPOCH);
    }

    @Etantdonné("l'établissement d'Abitibi qui a déclaré le locataire Entra ID de Santé Québec")
    public void fournisseurDeclare() {
        federation.enregistrer(new ConfigurationDeFederation(ABITIBI, "Entra ID de Santé Québec", URI.create(EMETTEUR),
                "telesoin", new ReferenceDeSecret("env:OIDC_SQ_AT"), "preferred_username", List.of(), null, false,
                true, "exploitant", DEBUT, MethodeDAuthentificationDuClient.CERTIFICAT, new LocataireEntra(TID),
                false));
    }

    @Etantdonné("{string} déjà lié à une identité du fournisseur")
    public void dejaLie(String compte) {
        federation.lier(new LiaisonInstitutionnelle(ABITIBI, new SujetInstitutionnel(EMETTEUR, "sub-ancien"), compte,
                DEBUT));
    }

    @Quand("l'administration prépare l'identifiant d'objet {string} pour {string}")
    public void preparer(String objet, String compte) {
        try {
            preparer.preparer(ADMINISTRATION, compte, new Demande(objet, null));
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }

    @Quand("l'administration révoque la liaison préparée de {string}")
    public void revoquer(String compte) {
        preparer.revoquer(ADMINISTRATION, compte);
    }

    @Quand("{int} jours passent sans que la personne se connecte")
    public void joursSansConnexion(int jours) {
        maintenant = maintenant.plus(Duration.ofDays(jours));
    }

    @Quand("la personne d'identifiant d'objet {string} se connecte")
    public void seConnecte(String objet) {
        IdentiteAttestee identite = new IdentiteAttestee("inf.tremblay", new SujetInstitutionnel(EMETTEUR,
                "sub-" + objet), maintenant, true, new IdentiteAttestee.AttributsDuLocataire(TID, objet, List.of()));
        Optional<LiaisonPreparee> attendue = new LiaisonsPreparees(preparees.ouvertes(ABITIBI))
                .attesteePar(identite, maintenant);
        attendue.ifPresent(liaison -> preparees.enregistrer(liaison.consommer(maintenant)));
        designe = attendue.map(LiaisonPreparee::compte);
    }

    @Alors("le compte désigné est {string}")
    public void compteDesigne(String compte) {
        assertThat(designe).contains(compte);
    }

    @Alors("aucun compte n'est désigné")
    public void aucunCompte() {
        assertThat(designe).isEmpty();
    }

    @Alors("aucune liaison préparée n'attend")
    public void aucuneEnAttente() {
        assertThat(preparer.enAttente(ADMINISTRATION)).isEmpty();
    }

    @Alors("la préparation est refusée")
    public void preparationRefusee() {
        assertThat(refus).isInstanceOf(LiaisonPrepareeImpossible.class);
    }

    @Alors("le compte est introuvable")
    public void introuvable() {
        assertThat(refus).isInstanceOf(RessourceIntrouvable.class);
    }
}
