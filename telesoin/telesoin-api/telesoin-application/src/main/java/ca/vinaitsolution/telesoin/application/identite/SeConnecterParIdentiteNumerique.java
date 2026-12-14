package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation.Invite;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotFederationsCitoyennes;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.FederationCitoyenne;
import ca.vinaitsolution.telesoin.domain.identite.GarantieDIdentiteInsuffisante;
import ca.vinaitsolution.telesoin.domain.identite.GenerateurDEtat;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteAttestee;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteNumeriqueNonLiee;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.identite.ProtocoleDeFederation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Connexion de l'usager ou du proche par l'identité numérique citoyenne de son établissement (US-649, ADR-0264; devis
 * 18.1, 18.4, 18.12) — en cible le SQIN, simulé en démonstration.
 *
 * <p><strong>Aucune liaison n'est créée ici.</strong> L'identité attestée ({@code iss} + {@code sub}) doit déjà être
 * liée à un compte de l'établissement, ce que seule l'activation fait; sinon la personne est renvoyée à son lien
 * d'invitation. Ni le nom, ni le courriel, ni le NAM que le fournisseur pourrait transmettre ne désignent un compte.
 *
 * <p><strong>Public citoyen seulement.</strong> Le compte lié doit être celui d'un usager ou d'un proche; un compte du
 * personnel ne s'ouvre jamais par cette porte, même lié par erreur.
 *
 * <p><strong>Garantie et second facteur (18.4).</strong> Le niveau de garantie attesté ({@code acr}) tient lieu du
 * second facteur s'il atteint le minimum de l'établissement. En deçà, le second facteur local est exigé s'il est actif;
 * faute de quoi la connexion est refusée et la personne utilise son mot de passe.
 *
 * <p><strong>Revalidation (18.7).</strong> La session vit au plus le délai de revalidation de l'établissement; au-delà,
 * elle repasse chez le fournisseur.
 */
public class SeConnecterParIdentiteNumerique {

    /** Les rôles qu'une identité citoyenne peut ouvrir; tout autre est refusé. */
    static final Set<Role> ROLES_CITOYENS = EnumSet.of(Role.ROLE_TS_USAGER, Role.ROLE_TS_PROCHE);

    /** La voie consignée au journal des authentifications : 32 caractères au plus (colonne {@code voie}). */
    static final String VOIE = "connexion-identite-numerique";

    private final Federation federation;
    private final DepotComptes comptes;
    private final OuvrirUneSession ouvrirUneSession;
    private final ReglesDeConnexion regles;
    private final JournalDesAuthentifications journal;
    private final Clock horloge;

    /** Le fournisseur citoyen de chaque établissement, son protocole, l'aléa des demandes et les liaisons. */
    public record Federation(DepotFederationsCitoyennes federations, ProtocoleDeFederation protocole,
                             GenerateurDEtat generateur, DepotLiaisonsALIdentiteNumerique liaisons) {
    }

    public SeConnecterParIdentiteNumerique(Federation federation, DepotComptes comptes,
                                           OuvrirUneSession ouvrirUneSession,
                                           OuvrirUneSession.Encadrement encadrement) {
        this.federation = federation;
        this.comptes = comptes;
        this.ouvrirUneSession = ouvrirUneSession;
        this.regles = encadrement.regles();
        this.journal = encadrement.journal();
        this.horloge = encadrement.horloge();
    }

    /** Ce que l'écran de connexion et l'écran d'activation proposent : un bouton par établissement qui l'offre. */
    public record Offre(String etablissement, String libelle) {
    }

    public List<Offre> offres() {
        return federation.federations().actives().stream()
                .map(offerte -> new Offre(offerte.etablissement().code(), offerte.fournisseur().libelle()))
                .sorted(Comparator.comparing(Offre::libelle))
                .toList();
    }

    /** Où envoyer la personne, et la demande à retenir côté serveur le temps de l'aller-retour. */
    public record Depart(String adresse, DemandeDeFederation demande) {
    }

    public Depart commencer(String etablissement) {
        FederationCitoyenne offerte = active(etablissementNomme(etablissement));
        DemandeDeFederation demande = new DemandeDeFederation(offerte.etablissement(), federation.generateur().etat(),
                federation.generateur().etat(), federation.generateur().etat(), Invite.CONNEXION, horloge.instant(),
                null);
        try {
            return new Depart(federation.protocole().adresseDAutorisation(offerte.fournisseur(), demande), demande);
        } catch (AttestationRefusee injoignable) {
            throw refuser(offerte.etablissement(), null, "départ impossible : " + injoignable.motif());
        }
    }

    /**
     * Issue d'une connexion par l'identité numérique.
     *
     * @param valableJusqua instant où la session devra repasser chez le fournisseur
     */
    public record Achevement(OuvrirUneSession.PremiereEtape etape, String etablissement, Instant valableJusqua) {
    }

    /**
     * Retour du fournisseur. La demande attendue vient de la session côté serveur, jamais de la requête.
     *
     * @throws IdentiteNumeriqueNonLiee      si aucune liaison n'existe : la personne doit d'abord activer son compte
     * @throws GarantieDIdentiteInsuffisante si la garantie n'atteint pas le minimum et qu'aucun second facteur local
     *                                       n'est actif
     * @throws AccesRefuse                   pour tout autre refus, indifférencié; le motif va au journal
     */
    public Achevement achever(String code, String etatRecu, DemandeDeFederation demande) {
        Instant maintenant = horloge.instant();
        if (demande == null || !demande.estValableA(maintenant) || !demande.concordeAvec(etatRecu) || code == null
                || code.isBlank()) {
            throw refuser(demande == null ? null : demande.etablissement(), null,
                    "demande absente, échue ou état discordant");
        }
        IdentifiantEtablissement etablissement = demande.etablissement();
        FederationCitoyenne offerte = active(etablissement);
        IdentiteAttestee identite = attester(offerte, demande, code);
        CompteUtilisateur compte = compteLie(etablissement, identite, maintenant);
        Etablissement ouvert = etablissementActif(compte);
        if (!offerte.garantieSuffisante(identite)) {
            return sansGarantieSuffisante(compte, etablissement);
        }
        Instant valableJusqua = maintenant.plus(regles.politiqueDe(compte).revalidationInstitutionnelle());
        OuvrirUneSession.SessionOuverte session = ouvrirUneSession.ouvrirPourDeBon(compte, ouvert, maintenant)
                .citoyenne(valableJusqua);
        return new Achevement(new OuvrirUneSession.PremiereEtape(session, false, compte.identifiant()),
                etablissement.code(), valableJusqua);
    }

    /** En deçà du minimum, le second facteur local tient lieu de la garantie; sans lui, le mot de passe reste. */
    private Achevement sansGarantieSuffisante(CompteUtilisateur compte, IdentifiantEtablissement etablissement) {
        if (ouvrirUneSession.facteurActif(compte)) {
            return new Achevement(new OuvrirUneSession.PremiereEtape(null, true, compte.identifiant()),
                    etablissement.code(), null);
        }
        journal.refus(etablissement, compte.identifiant(), VOIE + " : garantie insuffisante, aucun second facteur");
        throw new GarantieDIdentiteInsuffisante();
    }

    private IdentiteAttestee attester(FederationCitoyenne offerte, DemandeDeFederation demande, String code) {
        try {
            return federation.protocole().attester(offerte.fournisseur(), demande, code);
        } catch (AttestationRefusee refusee) {
            throw refuser(demande.etablissement(), null, "jeton refusé : " + refusee.motif());
        }
    }

    /** Le compte que l'activation a lié à cette identité : de l'établissement, citoyen, en état de se connecter. */
    private CompteUtilisateur compteLie(IdentifiantEtablissement etablissement, IdentiteAttestee identite,
                                        Instant maintenant) {
        LiaisonALIdentiteNumerique liaison = federation.liaisons().duSujet(etablissement, identite.sujet())
                .orElseThrow(() -> {
                    journal.refus(etablissement, "fournisseur-citoyen", VOIE + " : identité non liée");
                    return new IdentiteNumeriqueNonLiee();
                });
        CompteUtilisateur compte = comptes.parIdentifiantDeConnexion(liaison.compte())
                .filter(trouve -> trouve.etablissement().equals(etablissement))
                .filter(trouve -> ROLES_CITOYENS.containsAll(trouve.roles()))
                .orElseThrow(() -> refuser(etablissement, liaison.compte(), "liaison sans compte citoyen"));
        if (!compte.peutSeConnecterA(maintenant)) {
            throw refuser(etablissement, compte.identifiant(), "compte désactivé ou verrouillé");
        }
        return compte;
    }

    private Etablissement etablissementActif(CompteUtilisateur compte) {
        try {
            return ouvrirUneSession.etablissementActif(compte, VOIE + " : établissement inactif");
        } catch (AccesRefuse inactif) {
            // Même refus que les autres causes de cette porte : le motif est déjà au journal.
            throw refus();
        }
    }

    private FederationCitoyenne active(IdentifiantEtablissement etablissement) {
        return federation.federations().de(etablissement).filter(FederationCitoyenne::active)
                .orElseThrow(() -> refuser(etablissement, null, "identité numérique non offerte"));
    }

    private static IdentifiantEtablissement etablissementNomme(String etablissement) {
        try {
            return new IdentifiantEtablissement(etablissement);
        } catch (RegleMetierViolee invalide) {
            throw refus();
        }
    }

    private AccesRefuse refuser(IdentifiantEtablissement etablissement, String compte, String motif) {
        if (etablissement == null) {
            journal.compteInconnu("fournisseur-citoyen", VOIE + " : " + motif);
        } else {
            journal.refus(etablissement, compte == null ? "fournisseur-citoyen" : compte, VOIE + " : " + motif);
        }
        return refus();
    }

    private static AccesRefuse refus() {
        return new AccesRefuse("refus.application.identite.connexion-refusee-identite-numerique",
                "Connexion refusée par le service d'identité numérique.");
    }
}
