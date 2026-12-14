package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation.Invite;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotConfigurationsDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsInstitutionnelles;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsPreparees;
import ca.vinaitsolution.telesoin.domain.identite.GenerateurDEtat;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteAttestee;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonInstitutionnelle;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonPreparee;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonsPreparees;
import ca.vinaitsolution.telesoin.domain.identite.ProtocoleDeFederation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Connexion par le fournisseur d'identités de l'établissement (devis 18.1, 18.2, 18.7, 18.12;
 * ADR-0025).
 *
 * <p><strong>Aucun compte n'est créé ici.</strong> Le fournisseur atteste d'un identifiant ; si
 * aucun compte <em>de son établissement</em> ne lui correspond, la connexion échoue. Provisionner à
 * la volée ferait entrer quiconque figure dans l'annuaire — stagiaire, sous-traitant, compte de
 * service — dans un outil qui donne accès à des dossiers de santé. Et un fournisseur ne peut
 * attester que des comptes de l'établissement qui l'a déclaré : sans cette règle, l'annuaire d'un
 * établissement ouvrirait les comptes d'un autre.
 *
 * <p><strong>Les rôles ne viennent jamais du jeton.</strong> Ils viennent du compte.
 *
 * <p><strong>L'identité stable fait foi (ADR-0158).</strong> À la première connexion, le compte est retrouvé par la
 * revendication de rattachement (l'UPN, par exemple), puis lié au sujet attesté ({@code iss} + {@code sub}). Ensuite,
 * c'est le sujet qui désigne le compte : un UPN renommé suit la même personne, et un UPN — ou un courriel — réattribué à
 * une autre personne ne lui ouvre pas le compte de la première.
 *
 * <p><strong>Liaison préparée (ADR-0261).</strong> Avant la revendication, une liaison que l'administration a préparée
 * pour un compte de l'établissement, et que le jeton atteste ({@code oid} ou {@code sub}, même locataire), désigne le
 * compte : c'est ce qui permet à une personne de deux établissements du même locataire d'ouvrir son second compte,
 * que son UPN ne désigne pas. Elle sert une fois, et jamais par-dessus une liaison existante.
 *
 * <p><strong>Second facteur.</strong> Si l'établissement exige que son fournisseur atteste une
 * authentification multifacteur, cette attestation — signée, donc vérifiable — en tient lieu. Sinon
 * le facteur local reste exigé s'il est actif, et imposé aux comptes privilégiés.
 *
 * <p><strong>Désactivation (18.7).</strong> La session institutionnelle vit au plus le délai de
 * revalidation fixé par l'établissement; au-delà, elle doit repasser chez le fournisseur, qui refuse
 * une identité qu'il a désactivée. Aucune intervention manuelle n'est nécessaire.
 */
public class SeConnecterParFederation {

    /** Tolérance d'horloge entre la plateforme et le fournisseur, pour juger de la fraîcheur. */
    private static final Duration TOLERANCE = Duration.ofMinutes(2);

    private final DepotConfigurationsDeFederation configurations;
    private final ProtocoleDeFederation protocole;
    private final GenerateurDEtat generateur;
    private final DepotLiaisonsInstitutionnelles liaisons;
    private final PremiereConnexionInstitutionnelle premiereConnexion;
    private final DepotLiaisonsPreparees preparees;
    private final DepotComptes comptes;
    private final OuvrirUneSession ouvrirUneSession;
    private final ReglesDeConnexion regles;
    private final JournalDesAuthentifications journal;
    private final Clock horloge;

    /**
     * Le fournisseur, son protocole, la source d'aléa, les liaisons des sujets aux comptes, ce qui suit une première
     * connexion et les liaisons préparées par l'administration, réunis pour garder la signature lisible.
     */
    public record Federation(DepotConfigurationsDeFederation configurations, ProtocoleDeFederation protocole,
                             GenerateurDEtat generateur, DepotLiaisonsInstitutionnelles liaisons,
                             PremiereConnexionInstitutionnelle premiereConnexion, DepotLiaisonsPreparees preparees) {
    }

    public SeConnecterParFederation(Federation federation, DepotComptes comptes, OuvrirUneSession ouvrirUneSession,
                                    OuvrirUneSession.Encadrement encadrement) {
        this.configurations = federation.configurations();
        this.protocole = federation.protocole();
        this.generateur = federation.generateur();
        this.liaisons = federation.liaisons();
        this.premiereConnexion = federation.premiereConnexion();
        this.preparees = federation.preparees();
        this.comptes = comptes;
        this.ouvrirUneSession = ouvrirUneSession;
        this.regles = encadrement.regles();
        this.journal = encadrement.journal();
        this.horloge = encadrement.horloge();
    }

    /** Ce que l'écran de connexion propose : un bouton par établissement qui a activé son fournisseur. */
    public record Offre(String etablissement, String libelle) {
    }

    public List<Offre> offres() {
        return configurations.actives().stream()
                .map(configuration -> new Offre(configuration.etablissement().code(), configuration.libelle()))
                .sorted(Comparator.comparing(Offre::libelle))
                .toList();
    }

    /** Où envoyer la personne, et la demande à retenir côté serveur le temps de l'aller-retour. */
    public record Depart(String adresse, DemandeDeFederation demande) {
    }

    /**
     * Commence un aller-retour.
     *
     * @param compteAttendu pour une réauthentification, le compte de la session en cours
     */
    public Depart commencer(String etablissement, Invite invite, String compteAttendu) {
        ConfigurationDeFederation configuration = configurationActive(etablissement);
        DemandeDeFederation demande;
        try {
            demande = new DemandeDeFederation(configuration.etablissement(), generateur.etat(), generateur.etat(),
                    generateur.etat(), invite, horloge.instant(), compteAttendu);
        } catch (RegleMetierViolee invalide) {
            throw new AccesRefuse("refus.application.identite.demande-connexion-institutionnelle-incomplete",
                    "Cette demande de connexion institutionnelle est incomplète.");
        }
        try {
            return new Depart(protocole.adresseDAutorisation(configuration, demande), demande);
        } catch (AttestationRefusee injoignable) {
            // Découverte impossible : la personne doit l'apprendre ici, et non chez un fournisseur
            // qui ne répondra pas.
            throw refuser(configuration.etablissement(), null, "départ impossible : " + injoignable.motif());
        }
    }

    /**
     * Issue d'une connexion institutionnelle.
     *
     * @param valableJusqua instant où la session devra être revalidée chez le fournisseur
     * @param mfaAttestee   le fournisseur a attesté une authentification multifacteur exigée
     */
    public record Achevement(OuvrirUneSession.PremiereEtape etape, String etablissement, Instant valableJusqua,
                             boolean mfaAttestee) {
    }

    /**
     * Retour du fournisseur, pour une connexion.
     *
     * <p>La demande attendue vient de la session côté serveur, jamais de la requête : la comparer à
     * elle-même ne prouverait rien. Le refus est indifférencié; le motif va au journal.
     */
    public Achevement achever(String code, String etatRecu, DemandeDeFederation demande) {
        Instant maintenant = horloge.instant();
        Attestation attestation = attester(code, etatRecu, demande, Invite.CONNEXION, maintenant);
        CompteUtilisateur compte = attestation.compte();
        Etablissement etablissement;
        try {
            etablissement = ouvrirUneSession.etablissementActif(compte, "établissement inactif");
        } catch (AccesRefuse inactif) {
            // Même refus que les autres causes de cette porte : le motif est déjà au journal.
            throw refus();
        }
        Instant valableJusqua = maintenant.plus(regles.politiqueDe(compte).revalidationInstitutionnelle());
        String codeEtablissement = demande.etablissement().code();
        if (!attestation.mfaAttestee() && ouvrirUneSession.facteurActif(compte)) {
            return new Achevement(new OuvrirUneSession.PremiereEtape(null, true, compte.identifiant()), codeEtablissement,
                    valableJusqua, false);
        }
        OuvrirUneSession.SessionOuverte session = ouvrirUneSession.ouvrirPourDeBon(compte, etablissement, maintenant)
                .institutionnelle(codeEtablissement, valableJusqua, attestation.mfaAttestee());
        return new Achevement(new OuvrirUneSession.PremiereEtape(session, false, compte.identifiant()), codeEtablissement,
                valableJusqua, attestation.mfaAttestee());
    }

    /**
     * Retour du fournisseur, pour une réauthentification avant une action sensible (devis 18.9).
     *
     * <p>Le fournisseur doit attester le compte de la session, et nul autre : sinon, une seconde
     * personne authentifiée sur le même poste agirait sous l'identité de la première.
     *
     * @return l'instant de la nouvelle preuve d'identité
     */
    public Instant reauthentifier(String code, String etatRecu, DemandeDeFederation demande) {
        Instant maintenant = horloge.instant();
        attester(code, etatRecu, demande, Invite.REAUTHENTIFICATION, maintenant);
        journal.reussite(demande.etablissement(), demande.compteAttendu(), "réauthentification institutionnelle");
        return maintenant;
    }

    private record Attestation(CompteUtilisateur compte, boolean mfaAttestee) {
    }

    private Attestation attester(String code, String etatRecu, DemandeDeFederation demande, Invite attendue,
                                 Instant maintenant) {
        if (demande == null) {
            throw refus();
        }
        IdentifiantEtablissement etablissement = demande.etablissement();
        if (demande.invite() != attendue || !demande.estValableA(maintenant) || !demande.concordeAvec(etatRecu)
                || code == null || code.isBlank()) {
            // Sans cette liaison, un tiers ferait aboutir chez nous une autorisation obtenue ailleurs.
            throw refuser(etablissement, null, "demande absente, échue ou état discordant");
        }
        ConfigurationDeFederation configuration = configurations.de(etablissement)
                .filter(ConfigurationDeFederation::active)
                .orElseThrow(() -> refuser(etablissement, null, "fournisseur désactivé"));
        IdentiteAttestee identite = identiteAttestee(configuration, demande, code);
        CompteUtilisateur compte = compteDe(identite, demande, maintenant);
        return new Attestation(compte, configuration.mfaExigeeDuFournisseur() && identite.mfaAttestee());
    }

    private IdentiteAttestee identiteAttestee(ConfigurationDeFederation configuration, DemandeDeFederation demande,
                                              String code) {
        IdentiteAttestee identite;
        try {
            identite = protocole.attester(configuration, demande, code);
        } catch (AttestationRefusee refusee) {
            throw refuser(demande.etablissement(), null, "jeton refusé : " + refusee.motif());
        }
        if (configuration.mfaExigeeDuFournisseur() && !identite.mfaAttestee()) {
            throw refuser(demande.etablissement(), identite.identifiant(),
                    "jeton refusé : " + AttestationRefusee.Motif.MFA_NON_ATTESTEE);
        }
        boolean ancienne = demande.invite() == Invite.REAUTHENTIFICATION && identite.instantDAuthentification()
                .filter(instant -> instant.isBefore(demande.creeeA().minus(TOLERANCE))).isPresent();
        if (ancienne) {
            throw refuser(demande.etablissement(), identite.identifiant(),
                    "jeton refusé : " + AttestationRefusee.Motif.AUTHENTIFICATION_ANCIENNE);
        }
        return identite;
    }

    /**
     * Le compte de l'établissement du fournisseur, en état de se connecter, et — pour une
     * réauthentification — celui de la session.
     */
    private CompteUtilisateur compteDe(IdentiteAttestee identite, DemandeDeFederation demande, Instant maintenant) {
        IdentifiantEtablissement etablissement = demande.etablissement();
        Optional<LiaisonInstitutionnelle> liaison = liaisons.duSujet(etablissement, identite.sujet());
        Optional<LiaisonPreparee> preparee = liaison.isPresent() ? Optional.empty()
                : new LiaisonsPreparees(preparees.ouvertes(etablissement)).attesteePar(identite, maintenant);
        CompteUtilisateur compte = liaison.map(existante -> compteLie(existante, identite))
                .or(() -> preparee.map(attendue -> comptePrepare(attendue, identite)))
                .orElseGet(() -> compteARattacher(identite, etablissement));
        if (!compte.peutSeConnecterA(maintenant)) {
            // Un compte désactivé ou verrouillé le reste, quelle que soit la porte empruntée.
            throw refuser(etablissement, compte.identifiant(), "compte désactivé ou verrouillé");
        }
        if (demande.compteAttendu() != null && !demande.compteAttendu().equals(compte.identifiant())) {
            throw refuser(etablissement, compte.identifiant(), "réauthentification d'un autre compte");
        }
        if (liaison.isEmpty()) {
            lier(identite, etablissement, compte, maintenant);
            preparee.ifPresent(attendue -> consommer(attendue, maintenant));
        }
        return compte;
    }

    /** La première connexion de ce sujet : la liaison s'inscrit, et les groupes proposent leurs rôles. */
    private void lier(IdentiteAttestee identite, IdentifiantEtablissement etablissement, CompteUtilisateur compte,
                      Instant maintenant) {
        IdentiteAttestee.AttributsDuLocataire attributs = identite.attributs();
        liaisons.lier(new LiaisonInstitutionnelle(etablissement, identite.sujet(), compte.identifiant(), maintenant,
                attributs.locataire(), attributs.objet()));
        // Les groupes ne proposent un rôle qu'ici, à la première connexion; jamais recalculés ensuite (ADR-0249).
        premiereConnexion.constater(etablissement, compte.identifiant(), attributs.groupes(), maintenant);
    }

    /** La liaison préparée a servi : elle se clôt, et la trace dit que la personne l'a confirmée en se connectant. */
    private void consommer(LiaisonPreparee preparee, Instant maintenant) {
        preparees.enregistrer(preparee.consommer(maintenant));
        journal.reussite(preparee.etablissement(), preparee.compte(), "liaison institutionnelle préparée confirmée");
    }

    /**
     * Le compte que l'administration a préparé pour cette identité — à condition qu'il soit toujours de
     * l'établissement, et qu'aucun sujet de cet émetteur n'y soit déjà lié : une liaison préparée ne remplace jamais
     * une liaison existante.
     */
    private CompteUtilisateur comptePrepare(LiaisonPreparee preparee, IdentiteAttestee identite) {
        IdentifiantEtablissement etablissement = preparee.etablissement();
        CompteUtilisateur compte = comptes.parIdentifiantDeConnexion(preparee.compte())
                .filter(trouve -> trouve.etablissement().equals(etablissement))
                .orElseThrow(() -> refuser(etablissement, identite.identifiant(),
                        "liaison préparée sans compte de l'établissement"));
        if (liaisons.duCompte(etablissement, identite.sujet().emetteur(), compte.identifiant()).isPresent()) {
            throw refuser(etablissement, compte.identifiant(), "liaison préparée pour un compte déjà lié");
        }
        return compte;
    }

    /** Le sujet est déjà lié : c'est lui qui désigne le compte, quoi que dise désormais la revendication. */
    private CompteUtilisateur compteLie(LiaisonInstitutionnelle liaison, IdentiteAttestee identite) {
        return comptes.parIdentifiantDeConnexion(liaison.compte())
                .filter(trouve -> trouve.etablissement().equals(liaison.etablissement()))
                .orElseThrow(() -> refuser(liaison.etablissement(), identite.identifiant(),
                        "liaison institutionnelle sans compte de l'établissement"));
    }

    /**
     * Première connexion de ce sujet : le compte est retrouvé par la revendication de rattachement — à condition
     * qu'aucun <em>autre</em> sujet du même émetteur n'y soit déjà lié. Sinon la revendication a changé de titulaire
     * (UPN ou courriel réattribué), et le compte reste à la personne qui l'a lié la première.
     */
    private CompteUtilisateur compteARattacher(IdentiteAttestee identite, IdentifiantEtablissement etablissement) {
        CompteUtilisateur compte = comptes.parIdentifiantDeConnexion(identite.identifiant())
                .filter(trouve -> trouve.etablissement().equals(etablissement))
                .orElseThrow(() -> refuser(etablissement, identite.identifiant(),
                        "aucun compte de l'établissement pour cette identité"));
        boolean dejaLieAUnAutre = liaisons.duCompte(etablissement, identite.sujet().emetteur(), compte.identifiant())
                .filter(existante -> !existante.designe(identite.sujet())).isPresent();
        if (dejaLieAUnAutre) {
            throw refuser(etablissement, compte.identifiant(),
                    "revendication de rattachement réattribuée : le compte est lié à un autre sujet");
        }
        return compte;
    }

    private ConfigurationDeFederation configurationActive(String etablissement) {
        IdentifiantEtablissement identifiant;
        try {
            identifiant = new IdentifiantEtablissement(etablissement);
        } catch (RegleMetierViolee invalide) {
            throw refus();
        }
        return configurations.de(identifiant).filter(ConfigurationDeFederation::active)
                .orElseThrow(SeConnecterParFederation::refus);
    }

    private AccesRefuse refuser(IdentifiantEtablissement etablissement, String compte, String motif) {
        journal.refus(etablissement, compte == null ? "fournisseur-d-identites" : compte, motif);
        return refus();
    }

    private static AccesRefuse refus() {
        return new AccesRefuse("refus.application.identite.connexion-refusee-fournisseur-identites",
                "Connexion refusée par le fournisseur d'identités.");
    }
}
