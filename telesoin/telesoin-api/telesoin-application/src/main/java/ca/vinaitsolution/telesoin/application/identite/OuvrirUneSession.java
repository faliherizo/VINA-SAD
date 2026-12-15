package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.ConnexionInstitutionnelleExigee;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.identite.PolitiqueDAuthentification;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteur;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Ouverture d'une session : la seule porte d'entrée de la plateforme.
 *
 * <p>Elle remplace un mécanisme provisoire dans lequel l'identité — et surtout
 * <strong>l'établissement</strong> — voyageait dans des en-têtes HTTP. Ici, l'établissement vient
 * du compte, jamais de l'appelant.
 *
 * <p>Plusieurs refus, une seule réponse. Compte inconnu, mot de passe faux, compte verrouillé,
 * établissement suspendu : l'écran reçoit le même message. Le motif exact, lui, est journalisé
 * ({@link JournalDesAuthentifications}).
 *
 * <p>Le comptage des échecs s'applique <strong>même à un mot de passe correct sur un compte
 * verrouillé</strong>, aux seuils que fixe l'établissement (devis 18.14).
 *
 * <p>Depuis ADR-0025, la porte du mot de passe est aussi celle des <strong>comptes locaux
 * limités</strong> : quand l'établissement exige la connexion institutionnelle, son personnel ne
 * passe plus par ici, sauf accès local expressément autorisé — et le second facteur est imposé à
 * ce compte comme à tout compte privilégié (devis 18.3, 18.5).
 */
public class OuvrirUneSession {

    private final DepotSecondsFacteurs depotFacteurs;
    private final CalculTotp calcul;
    private final DepotComptes depotComptes;
    private final DepotEtablissements depotEtablissements;
    private final EmpreinteMotDePasse empreintes;
    private final ReglesDeConnexion regles;
    private final JournalDesAuthentifications journal;
    private final Clock horloge;
    private final DossiersEnVigueur dossiers;

    /**
     * Ce dont la session a besoin au-delà des ports d'identité, réuni pour garder la signature lisible.
     *
     * @param dossiers le dossier en vigueur d'un usager après les fusions (US-647)
     */
    public record Encadrement(ReglesDeConnexion regles, JournalDesAuthentifications journal, Clock horloge,
                              DossiersEnVigueur dossiers) {

        /** Sans lecture des fusions : chaque compte d'usager ouvre le dossier de son identité métier. */
        public Encadrement(ReglesDeConnexion regles, JournalDesAuthentifications journal, Clock horloge) {
            this(regles, journal, horloge, DossiersEnVigueur.AUCUNE_FUSION);
        }
    }

    public OuvrirUneSession(DepotSecondsFacteurs depotFacteurs, CalculTotp calcul, DepotComptes depotComptes,
                            DepotEtablissements depotEtablissements, EmpreinteMotDePasse empreintes,
                            Encadrement encadrement) {
        this.depotFacteurs = depotFacteurs;
        this.calcul = calcul;
        this.depotComptes = depotComptes;
        this.depotEtablissements = depotEtablissements;
        this.empreintes = empreintes;
        this.regles = encadrement.regles();
        this.journal = encadrement.journal();
        this.horloge = encadrement.horloge();
        this.dossiers = encadrement.dossiers();
    }

    /**
     * Règles que la session devra faire respecter tant qu'elle vit (devis 18.7, 18.9, 18.14).
     *
     * @param inactivite                  au-delà sans activité, la session se ferme
     * @param fenetreDeReauthentification ancienneté maximale de la preuve d'identité pour une action
     *                                    sensible
     * @param authentifieeA               instant de la dernière preuve d'identité
     * @param valableJusqua               pour une session institutionnelle, l'instant où elle doit être
     *                                    revalidée chez le fournisseur; {@code null} sinon
     * @param etablissementFederation     établissement dont le fournisseur a ouvert la session;
     *                                    {@code null} pour une connexion par mot de passe
     * @param secondFacteurAEnroler       le second facteur est imposé à ce compte et n'est pas encore
     *                                    configuré : la session ne sert qu'à l'enrôler
     */
    public record Cadre(Duration inactivite, Duration fenetreDeReauthentification, Instant authentifieeA,
                        Instant valableJusqua, String etablissementFederation, boolean secondFacteurAEnroler) {

        /**
         * La même session, ouverte par le fournisseur d'un établissement et à revalider à cette
         * échéance. Une authentification multifacteur attestée par le fournisseur tient lieu du
         * second facteur imposé (devis 18.4) : il n'y a alors rien à enrôler.
         */
        public Cadre institutionnel(String etablissement, Instant echeance, boolean mfaAttestee) {
            return new Cadre(inactivite, fenetreDeReauthentification, authentifieeA, echeance, etablissement,
                    secondFacteurAEnroler && !mfaAttestee);
        }

        /**
         * La même session, ouverte par l'identité numérique citoyenne et à revalider à cette échéance (US-649,
         * ADR-0264). Seule une garantie qui atteint le minimum de l'établissement l'ouvre : elle tient lieu du second
         * facteur, rien n'est à enrôler. Aucun établissement de fédération n'y est noté : la réauthentification
         * institutionnelle est celle du personnel.
         */
        public Cadre citoyen(Instant echeance) {
            return new Cadre(inactivite, fenetreDeReauthentification, authentifieeA, echeance, null, false);
        }
    }

    /**
     * Identité d'une session ouverte.
     *
     * @param motDePasseAChanger     le mot de passe initial est connu de deux personnes ; l'écran doit
     *                               conduire à le changer avant toute autre chose
     * @param identifiantDeConnexion le compte, tel qu'on le retrouve pour une réauthentification
     * @param identiteDuCompte       l'identité métier du compte lui-même : celle de la session, sauf pour l'usager
     *                               dont le dossier a été versé dans un autre (US-647), dont la session ouvre le
     *                               dossier conservé
     */
    public record SessionOuverte(String identifiant, String nomAffichage, String etablissement,
                                 String nomEtablissement, List<String> roles,
                                 boolean motDePasseAChanger, String identifiantDeConnexion, Cadre cadre,
                                 String identiteDuCompte) {

        public SessionOuverte {
            identiteDuCompte = identiteDuCompte == null ? identifiant : identiteDuCompte;
        }

        /** Une session dont l'identité est celle du compte. */
        public SessionOuverte(String identifiant, String nomAffichage, String etablissement, String nomEtablissement,
                              List<String> roles, boolean motDePasseAChanger, String identifiantDeConnexion,
                              Cadre cadre) {
            this(identifiant, nomAffichage, etablissement, nomEtablissement, roles, motDePasseAChanger,
                    identifiantDeConnexion, cadre, identifiant);
        }

        public SessionOuverte institutionnelle(String etablissementFederation, Instant echeance,
                                               boolean mfaAttestee) {
            return new SessionOuverte(identifiant, nomAffichage, etablissement, nomEtablissement, roles,
                    motDePasseAChanger, identifiantDeConnexion,
                    cadre.institutionnel(etablissementFederation, echeance, mfaAttestee), identiteDuCompte);
        }

        /** La même session, ouverte par l'identité numérique citoyenne à garantie suffisante (US-649). */
        public SessionOuverte citoyenne(Instant echeance) {
            return new SessionOuverte(identifiant, nomAffichage, etablissement, nomEtablissement, roles,
                    motDePasseAChanger, identifiantDeConnexion, cadre.citoyen(echeance), identiteDuCompte);
        }
    }

    /**
     * Résultat de la première étape : session ouverte, ou second facteur exigé.
     *
     * <p>Deux issues et non une valeur nulle : la distinction se lit dans le type, et l'écran doit
     * la traiter pour compiler.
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
        if (identifiants == null || estVide(identifiants.identifiant()) || estVide(identifiants.motDePasse())) {
            throw refus();
        }
        CompteUtilisateur compte = compteAuthentifie(identifiants, maintenant);
        Etablissement etablissement = etablissementActif(compte, "établissement inactif");
        boolean accesLocal = regles.accesLocalEnVigueur(compte, maintenant);
        if (regles.politiqueDe(compte).refuseLeMotDePasseLocal(compte.roles(), accesLocal)) {
            journal.refus(compte.etablissement(), compte.identifiant(), "connexion institutionnelle exigée");
            throw new ConnexionInstitutionnelleExigee();
        }
        /*
         * Le mot de passe est juste — la session n'est pas ouverte pour autant si un second facteur
         * est actif : rien n'est rendu de l'identité. La connexion n'est constatée qu'à la seconde
         * étape, faute de quoi le journal daterait une connexion qui n'a peut-être jamais abouti.
         */
        if (facteurActif(compte)) {
            return new PremiereEtape(null, true, compte.identifiant());
        }
        return new PremiereEtape(ouvrirPourDeBon(compte, etablissement, maintenant), false, compte.identifiant());
    }

    /**
     * Vérifie le mot de passe et compte l'échec au seuil de l'établissement.
     *
     * <p>Compte inconnu : même délai, même message — l'empreinte est calculée à vide plutôt que
     * court-circuitée, sans quoi l'écart de temps de réponse énumérerait les comptes. Calculée par le port, au coût
     * des comptes réels (US-648) : l'ancienne empreinte leurre, figée à un coût moindre, répondait plus vite.
     */
    private CompteUtilisateur compteAuthentifie(Identifiants identifiants, Instant maintenant) {
        Optional<CompteUtilisateur> trouve = depotComptes.parIdentifiantDeConnexion(
                identifiants.identifiant().trim().toLowerCase());
        if (trouve.isEmpty()) {
            empreintes.eprouverAVide(identifiants.motDePasse());
            journal.compteInconnu(identifiants.identifiant(), "mot-de-passe", "identifiant inconnu");
            throw refus();
        }
        CompteUtilisateur compte = trouve.get();
        boolean motDePasseJuste = empreintes.correspond(identifiants.motDePasse(), compte.empreinteMotDePasse());
        boolean ouvert = compte.peutSeConnecterA(maintenant);
        if (!motDePasseJuste || !ouvert) {
            compte.constaterUnEchec(maintenant, regles.politiqueDe(compte).verrouillage());
            depotComptes.enregistrer(compte);
            journal.refus(compte.etablissement(), compte.identifiant(),
                    motDePasseJuste ? "compte désactivé ou verrouillé" : "mot de passe erroné");
            if (ouvert && compte.estVerrouilleA(maintenant)) {
                journal.verrouillage(compte.etablissement(), compte.identifiant(),
                        "mot de passe : seuil d'échecs atteint");
            }
            throw refus();
        }
        return compte;
    }

    /**
     * Seconde étape : le code temporel, ou un code de secours.
     *
     * <p>Le refus est <strong>indifférencié</strong>, comme à la première étape. Seul le
     * verrouillage se dit : c'est la seule information qui évite de s'acharner.
     */
    public SessionOuverte acheverAvecLeSecondFacteur(String identifiantCompte, String code,
                                                     boolean codeDeSecours) {
        Instant maintenant = horloge.instant();
        CompteUtilisateur compte = depotComptes.parIdentifiantDeConnexion(identifiantCompte)
                .orElseThrow(OuvrirUneSession::refus);
        SecondFacteur facteur = depotFacteurs.parCompte(identifiantCompte).orElseThrow(OuvrirUneSession::refus);
        if (!compte.peutSeConnecterA(maintenant)) {
            journal.refus(compte.etablissement(), compte.identifiant(),
                    "second facteur : compte désactivé ou verrouillé");
            throw refus();
        }
        if (!codeAccepte(compte, facteur, new Code(code, codeDeSecours), maintenant)) {
            journal.refus(compte.etablissement(), compte.identifiant(), "second facteur erroné");
            throw refus();
        }
        return ouvrirPourDeBon(compte, etablissementActif(compte, "établissement inactif"), maintenant);
    }

    /**
     * Réauthentification avant une action sensible (devis 18.9, 18.14).
     *
     * <p>Le mot de passe, puis le second facteur s'il est actif : la preuve exigée pour agir ne
     * doit pas être plus faible que celle exigée pour entrer. Les échecs comptent au verrouillage,
     * sans quoi une session laissée ouverte deviendrait un banc d'essai de mots de passe.
     *
     * @return l'instant de la nouvelle preuve d'identité
     */
    public Instant reauthentifier(String identifiantCompte, String motDePasse, String code) {
        return reauthentifierAvecLesMethodes(identifiantCompte, motDePasse, code).instant();
    }

    /**
     * La nouvelle preuve d'identité et les méthodes réellement franchies (RFC 8176) : {@code pwd}, puis {@code otp} si le
     * second facteur était actif et son code accepté. Ce qu'une signature personnelle atteste (ADR-0126).
     */
    public record PreuveDIdentite(Instant instant, java.util.Set<String> methodes) {
    }

    /** Comme {@link #reauthentifier}, en disant aussi quelles méthodes la preuve a franchies. */
    public PreuveDIdentite reauthentifierAvecLesMethodes(String identifiantCompte, String motDePasse, String code) {
        Instant maintenant = horloge.instant();
        if (estVide(identifiantCompte) || estVide(motDePasse)) {
            throw refus();
        }
        CompteUtilisateur compte = compteAuthentifie(new Identifiants(identifiantCompte, motDePasse), maintenant);
        Optional<SecondFacteur> facteur = depotFacteurs.parCompte(compte.identifiant()).filter(SecondFacteur::estActif);
        if (facteur.isPresent()
                && (estVide(code) || !codeAccepte(compte, facteur.get(), new Code(code.strip(), false), maintenant))) {
            journal.refus(compte.etablissement(), compte.identifiant(), "réauthentification : second facteur erroné");
            throw refus();
        }
        journal.reussite(compte.etablissement(), compte.identifiant(), "réauthentification");
        return new PreuveDIdentite(maintenant, facteur.isPresent() ? java.util.Set.of("pwd", "otp")
                : java.util.Set.of("pwd"));
    }

    /** Le code saisi, et s'il s'agit d'un code de secours. */
    private record Code(String valeur, boolean deSecours) {
    }

    private boolean codeAccepte(CompteUtilisateur compte, SecondFacteur facteur, Code code, Instant maintenant) {
        boolean ouvert = !facteur.estVerrouilleA(maintenant);
        try {
            boolean accepte = code.deSecours()
                    ? facteur.consommerUnCodeDeSecours(code.valeur(), empreintes, maintenant)
                    : facteur.verifier(code.valeur(), calcul, maintenant);
            if (!accepte && ouvert && facteur.estVerrouilleA(maintenant)) {
                journal.verrouillage(compte.etablissement(), compte.identifiant(),
                        "second facteur : seuil d'échecs atteint");
            }
            return accepte;
        } catch (RegleMetierViolee verrou) {
            // Le verrouillage doit être *dit* : « reprenez dans quelques minutes » ne renseigne pas
            // sur le compte, et évite de s'acharner. Le refus, lui, laisse sa trace comme les autres.
            journal.refus(compte.etablissement(), compte.identifiant(), "second facteur verrouillé ou inactif");
            // Les deux seuls refus de verifier et de consommerUnCodeDeSecours, dans l'ordre où le second
            // facteur les oppose : inactif d'abord, verrouillé ensuite.
            throw facteur.estActif()
                    ? new AccesRefuse("refus.application.identite.second-facteur-verrouille",
                            "Trop de codes erronés. Reprenez dans quelques minutes.")
                    : new AccesRefuse("refus.application.identite.second-facteur-inactif",
                            "Ce second facteur n'est pas actif.");
        } finally {
            depotFacteurs.enregistrer(facteur);
        }
    }

    /**
     * Ouvre pour de bon : c'est ici, et ici seulement, que l'identité est rendue.
     *
     * <p>Un seul endroit compose l'identité rendue et son cadre : deux auraient fini par diverger,
     * et l'un des deux aurait oublié une vérification.
     */
    public SessionOuverte ouvrirPourDeBon(CompteUtilisateur compte, Etablissement etablissement,
                                          Instant maintenant) {
        compte.constaterUneConnexion(maintenant);
        depotComptes.enregistrer(compte);
        journal.reussite(compte.etablissement(), compte.identifiant(), "session ouverte");
        PolitiqueDAuthentification politique = regles.politiqueDe(compte);
        boolean aEnroler = regles.imposeLeSecondFacteur(compte, maintenant) && !facteurActif(compte);
        Cadre cadre = new Cadre(politique.inactivite(), politique.fenetreDeReauthentification(), maintenant,
                null, null, aEnroler);
        // L'identité métier, non l'identifiant de connexion : c'est elle que le domaine compare au
        // dossier de l'usager.
        return new SessionOuverte(identiteDeSession(compte), compte.nomAffichage(),
                compte.etablissement().code(), etablissement.nom(), libelles(compte.roles()),
                compte.motDePasseAChanger(), compte.identifiant(), cadre, compte.identifiantMetier());
    }

    /**
     * L'identité que la session porte (US-647, ADR-0243) : pour un usager dont le dossier a été versé dans un autre,
     * le dernier dossier conservé — il y retrouve ses données, et {@code AccesAuDossier} n'a qu'une identité à
     * comparer. Résolue ici, à la seule porte qui compose l'identité, plutôt qu'à chaque décision d'accès : le domaine
     * reste une fonction pure de l'identité reçue. Le changement de dossier se consigne au journal.
     */
    private String identiteDeSession(CompteUtilisateur compte) {
        String identite = compte.identifiantMetier();
        if (identite == null || !compte.roles().contains(Role.ROLE_TS_USAGER)) {
            return identite;
        }
        String enVigueur = dossiers.enVigueur(compte.etablissement(), identite);
        if (!enVigueur.equals(identite)) {
            journal.reussite(compte.etablissement(), compte.identifiant(), "session ouverte au dossier conservé");
        }
        return enVigueur;
    }

    /** L'établissement n'est plus raccordé : ses données demeurent, ses sessions ne s'ouvrent plus. */
    Etablissement etablissementActif(CompteUtilisateur compte, String motif) {
        Etablissement etablissement = depotEtablissements.parIdentifiant(compte.etablissement())
                .filter(Etablissement::actif)
                .orElse(null);
        if (etablissement == null) {
            journal.refus(compte.etablissement(), compte.identifiant(), motif);
            throw refus();
        }
        return etablissement;
    }

    boolean facteurActif(CompteUtilisateur compte) {
        return depotFacteurs.parCompte(compte.identifiant()).map(SecondFacteur::estActif).orElse(false);
    }

    private static AccesRefuse refus() {
        return new AccesRefuse("refus.application.identite.identifiant-mot-passe-incorrect",
                "Identifiant ou mot de passe incorrect.");
    }

    private static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }

    private static List<String> libelles(Set<Role> roles) {
        return roles.stream().map(Role::name).sorted().toList();
    }
}
