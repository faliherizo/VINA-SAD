package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteur;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Ouverture d'une session : la seule porte d'entrée de la plateforme.
 *
 * <p>Elle remplace un mécanisme provisoire dans lequel l'identité — et surtout
 * <strong>l'établissement</strong> — voyageait dans des en-têtes HTTP. Le cloisonnement était donc
 * rigoureux en base et ouvert à la porte : il suffisait de changer un en-tête pour lire les
 * dossiers d'un autre établissement. Ici, l'établissement vient du compte, jamais de l'appelant.
 *
 * <p>Trois refus, une seule réponse. Compte inconnu, mot de passe faux, compte verrouillé,
 * établissement suspendu : l'écran reçoit le même message. Distinguer « ce compte n'existe pas » de
 * « ce mot de passe est faux » offrirait à qui essaie la liste des comptes existants. Le motif
 * exact, lui, est journalisé.
 *
 * <p>Le comptage des échecs s'applique <strong>même à un mot de passe correct sur un compte
 * verrouillé</strong> : sans quoi le verrou se contourne en attendant qu'il expire pendant qu'on
 * continue d'essayer.
 */
public class OuvrirUneSession {

    private final DepotSecondsFacteurs depotFacteurs;
    private final CalculTotp calcul;
    private final DepotComptes depotComptes;
    private final DepotEtablissements depotEtablissements;
    private final EmpreinteMotDePasse empreintes;
    private final Clock horloge;

    public OuvrirUneSession(DepotSecondsFacteurs depotFacteurs, CalculTotp calcul,
                            DepotComptes depotComptes, DepotEtablissements depotEtablissements,
                            EmpreinteMotDePasse empreintes, Clock horloge) {
        this.depotFacteurs = depotFacteurs;
        this.calcul = calcul;
        this.depotComptes = depotComptes;
        this.depotEtablissements = depotEtablissements;
        this.empreintes = empreintes;
        this.horloge = horloge;
    }

    /**
     * Identité d'une session ouverte.
     *
     * @param motDePasseAChanger le mot de passe initial est connu de deux personnes ; l'écran doit
     *                           conduire à le changer avant toute autre chose
     */
    public record SessionOuverte(String identifiant, String nomAffichage, String etablissement,
                                 String nomEtablissement, List<String> roles,
                                 boolean motDePasseAChanger) {
    }

    /**
     * Résultat de la première étape : session ouverte, ou second facteur exigé.
     *
     * <p>Deux issues et non une valeur nulle : un appelant qui reçoit « session ouverte = null »
     * peut l'oublier, et ouvrirait alors une session sur un mot de passe seul. Ici la distinction
     * se lit dans le type, et l'écran doit la traiter pour compiler.
     *
     * @param identifiantCompte l'identifiant de connexion, retenu le temps de la seconde étape ;
     *                          jamais rendu au navigateur
     */
    public record PremiereEtape(SessionOuverte session, boolean secondFacteurExige,
                                 String identifiantCompte) {
    }

    public record Identifiants(String identifiant, String motDePasse) {
    }

    public PremiereEtape executer(Identifiants identifiants) {
        Instant maintenant = horloge.instant();

        if (identifiants == null || estVide(identifiants.identifiant())
                || estVide(identifiants.motDePasse())) {
            throw refus();
        }

        Optional<CompteUtilisateur> trouve = depotComptes.parIdentifiantDeConnexion(
                identifiants.identifiant().trim().toLowerCase());
        if (trouve.isEmpty()) {
            // Même délai, même message : un compte inconnu ne doit pas se distinguer d'un mot de
            // passe faux, ni par le texte, ni par le temps de réponse. L'empreinte est donc
            // calculée à vide plutôt que court-circuitée.
            empreintes.correspond(identifiants.motDePasse(), EMPREINTE_LEURRE);
            throw refus();
        }

        CompteUtilisateur compte = trouve.get();
        boolean motDePasseJuste =
                empreintes.correspond(identifiants.motDePasse(), compte.empreinteMotDePasse());

        if (!motDePasseJuste || !compte.peutSeConnecterA(maintenant)) {
            compte.constaterUnEchec(maintenant);
            depotComptes.enregistrer(compte);
            throw refus();
        }

        Etablissement etablissement = depotEtablissements.parIdentifiant(compte.etablissement())
                .orElseThrow(OuvrirUneSession::refus);
        if (!etablissement.actif()) {
            // L'établissement n'est plus raccordé : ses données demeurent, ses sessions ne
            // s'ouvrent plus.
            throw refus();
        }

        /*
         * Le mot de passe est juste — la session n'est pas ouverte pour autant.
         *
         * Si un second facteur est actif, on s'arrête ici : rien n'est rendu de l'identité, ni le
         * nom, ni les rôles, ni l'établissement. Les rendre « en attendant » suffirait à contourner
         * le facteur, puisqu'un appelant qui ignore la seconde étape disposerait déjà de tout ce
         * qu'il cherchait.
         *
         * La connexion n'est pas non plus constatée : elle ne l'est qu'à l'issue de la seconde
         * étape, faute de quoi le journal daterait une connexion qui n'a peut-être jamais abouti.
         */
        boolean facteurExige = depotFacteurs.parCompte(compte.identifiant())
                .map(facteur -> facteur.estActif())
                .orElse(false);
        if (facteurExige) {
            return new PremiereEtape(null, true, compte.identifiant());
        }

        return new PremiereEtape(ouvrirPourDeBon(compte, etablissement, maintenant), false,
                compte.identifiant());
    }

    /**
     * Seconde étape : le code temporel, ou un code de secours.
     *
     * <p>Le refus est <strong>indifférencié</strong>, comme à la première étape : un code faux, un
     * facteur absent, un compte devenu inactif ou un établissement débranché rendent le même
     * message. Distinguer renseignerait sur l'état d'un compte qu'on n'a pas fini d'authentifier.
     *
     * <p>La connexion n'est constatée qu'ici. La constater à la première étape aurait daté au
     * journal des connexions qui n'ont jamais abouti — et masqué, du même coup, une campagne de
     * mots de passe devinés qui s'arrêterait faute de second facteur.
     */
    public SessionOuverte acheverAvecLeSecondFacteur(String identifiantCompte, String code,
                                                     boolean codeDeSecours) {
        Instant maintenant = horloge.instant();

        CompteUtilisateur compte = depotComptes.parIdentifiantDeConnexion(identifiantCompte)
                .orElseThrow(OuvrirUneSession::refus);
        SecondFacteur facteur = depotFacteurs.parCompte(identifiantCompte)
                .orElseThrow(OuvrirUneSession::refus);

        if (!compte.peutSeConnecterA(maintenant)) {
            throw refus();
        }

        boolean accepte;
        try {
            accepte = codeDeSecours
                    ? facteur.consommerUnCodeDeSecours(code, empreintes, maintenant)
                    : facteur.verifier(code, calcul, maintenant);
        } catch (RegleMetierViolee verrou) {
            // Le verrouillage doit être *dit* : « reprenez dans quelques minutes » est la seule
            // information qui évite de s'acharner, et elle ne renseigne pas sur le compte.
            depotFacteurs.enregistrer(facteur);
            throw new AccesRefuse(verrou.getMessage());
        }
        depotFacteurs.enregistrer(facteur);

        if (!accepte) {
            throw refus();
        }

        Etablissement etablissement = depotEtablissements.parIdentifiant(compte.etablissement())
                .orElseThrow(OuvrirUneSession::refus);
        if (!etablissement.actif()) {
            throw refus();
        }
        return ouvrirPourDeBon(compte, etablissement, maintenant);
    }

    /**
     * Ouvre pour de bon : c'est ici, et ici seulement, que l'identité est rendue.
     *
     * <p>Appelé par la première étape lorsqu'aucun second facteur n'est actif, et par la seconde
     * lorsqu'un code a été vérifié. Un seul endroit compose l'identité rendue : deux auraient fini
     * par diverger, et l'un des deux aurait oublié une vérification.
     */
    public SessionOuverte ouvrirPourDeBon(CompteUtilisateur compte, Etablissement etablissement,
                                          Instant maintenant) {
        compte.constaterUneConnexion(maintenant);
        depotComptes.enregistrer(compte);

        // L'identité métier, non l'identifiant de connexion : c'est elle que le domaine compare au
        // dossier de l'usager, et c'est ce qui permet à celui-ci de se connecter sous un nom
        // lisible plutôt que sous l'UUID de sa fiche.
        return new SessionOuverte(compte.identifiantMetier(), compte.nomAffichage(),
                compte.etablissement().code(), etablissement.nom(), libelles(compte.roles()),
                compte.motDePasseAChanger());
    }

    /**
     * Empreinte factice, comparée quand le compte n'existe pas.
     *
     * <p>Sans elle, une réponse immédiate signalerait « ce compte n'existe pas » — la comparaison
     * d'empreinte coûte quelques dizaines de millisecondes, et cet écart se mesure depuis
     * l'extérieur. L'énumération des comptes redeviendrait possible sans lire un seul message.
     */
    private static final String EMPREINTE_LEURRE =
            "$2a$10$7EqJtq98hPqEX7fNZaFWoOa1u7Y8XmZ2xk5nQ0lQ8y3nT1oI3sK9C";

    private static AccesRefuse refus() {
        return new AccesRefuse("Identifiant ou mot de passe incorrect.");
    }

    private static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }

    private static List<String> libelles(Set<Role> roles) {
        return roles.stream().map(Role::name).sorted().toList();
    }
}
