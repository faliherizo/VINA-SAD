package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * Compte d'accès à la plateforme.
 *
 * <p>Quatre invariants portent tout le reste :
 *
 * <ul>
 *   <li><strong>un compte appartient à un seul établissement</strong>, et cet établissement n'est
 *       jamais fourni par l'appelant. C'est le défaut que cet agrégat referme : l'identité voyageait
 *       dans un en-tête, et rien n'empêchait de se déclarer d'un autre établissement pour lire ses
 *       dossiers. Le cloisonnement était rigoureux en base et ouvert à la porte ;</li>
 *   <li><strong>le mot de passe n'existe pas ici</strong> — seule son empreinte. L'agrégat ne sait
 *       ni la calculer ni la comparer : il délègue à un port, parce qu'un algorithme d'empreinte se
 *       remplace (les paramètres de coût vieillissent) et qu'un domaine qui l'incorporerait
 *       vieillirait avec lui ;</li>
 *   <li><strong>les échecs se comptent</strong>, et le compte se verrouille. Sans cela, un mot de
 *       passe se devine par force brute, et rien dans le dossier n'en garderait trace ;</li>
 *   <li><strong>un compte se désactive, jamais ne s'efface</strong> : ses actes restent au journal
 *       d'utilisation, et un journal qui désigne un compte inexistant ne s'audite plus.</li>
 * </ul>
 */
public final class CompteUtilisateur {

    /**
     * Seuil par défaut, tant que l'établissement n'en fixe pas d'autre ({@link SeuilsDeVerrouillage}) :
     * cinq essais suffisent à qui connaît son mot de passe.
     */
    public static final int ECHECS_AVANT_VERROUILLAGE = 5;

    /**
     * Durée du verrouillage par défaut.
     *
     * <p>Temporaire, non définitif : un verrouillage définitif transforme une tentative
     * d'intrusion en déni de service contre la personne visée, qui ne peut plus travailler.
     */
    public static final Duration DUREE_DE_VERROUILLAGE = Duration.ofMinutes(15);

    private final String identifiant;
    /**
     * Identité sous laquelle le compte agit dans le domaine.
     *
     * <p>Distincte de l'identifiant de connexion, et c'est ce qui permet à un usager de se
     * connecter. Le domaine reconnaît l'usager en comparant l'identifiant de l'appelant à celui de
     * son dossier — un UUID. Sans cette distinction, l'usager devrait ouvrir sa session en tapant
     * « 11111111-1111-4111-8111-111111111111 », ce que personne ne fait.
     *
     * <p>Pour un professionnel, les deux se confondent : son identifiant de connexion est déjà
     * celui que le journal d'utilisation retient.
     */
    private final String identifiantMetier;
    private final IdentifiantEtablissement etablissement;
    private final String nomAffichage;
    private final Set<Role> roles;
    private final Instant creeA;

    private String empreinteMotDePasse;
    private boolean actif;
    private int echecsConsecutifs;
    private Instant verrouilleJusqua;
    private Instant derniereConnexion;
    private boolean motDePasseAChanger;

    private CompteUtilisateur(String identifiant, String identifiantMetier,
                              IdentifiantEtablissement etablissement,
                              String nomAffichage, Set<Role> roles, String empreinteMotDePasse,
                              Instant creeA) {
        this.identifiant = identifiant;
        this.identifiantMetier = identifiantMetier == null || identifiantMetier.isBlank()
                ? identifiant : identifiantMetier;
        this.etablissement = etablissement;
        this.nomAffichage = nomAffichage;
        this.roles = EnumSet.copyOf(roles);
        this.empreinteMotDePasse = empreinteMotDePasse;
        this.creeA = creeA;
        this.actif = true;
    }

    /** Ce qu'il faut pour ouvrir un compte, en un objet — la signature resterait sinon illisible. */
    public record Ouverture(String identifiant, String identifiantMetier,
                            IdentifiantEtablissement etablissement, String nomAffichage,
                            Set<Role> roles, String empreinteMotDePasse,
                            boolean motDePasseAChanger) {
    }

    public static CompteUtilisateur ouvrir(Ouverture ouverture, Instant maintenant) {
        if (ouverture.identifiant() == null || ouverture.identifiant().isBlank()) {
            throw new RegleMetierViolee("refus.domaine.identite.compte-porte-toujours-identifiant-connexion",
                    "Un compte porte toujours un identifiant de connexion.");
        }
        if (ouverture.etablissement() == null) {
            throw new RegleMetierViolee(
                    "refus.domaine.identite.compte-appartient-etablissement-sans-lui-ses", "Un compte appartient à un établissement : sans lui, ses lectures ne seraient "
                            + "cloisonnées par rien.");
        }
        if (ouverture.nomAffichage() == null || ouverture.nomAffichage().isBlank()) {
            throw new RegleMetierViolee("refus.domaine.identite.nom-affiche-obligatoire",
                    "Le nom affiché est obligatoire.");
        }
        if (ouverture.roles() == null || ouverture.roles().isEmpty()) {
            throw new RegleMetierViolee(
                    "refus.domaine.identite.compte-sans-role-ouvre-application-entierement", "Un compte sans rôle ouvre une application entièrement vide : mieux vaut le "
                            + "refuser que de laisser croire à une panne.");
        }
        if (ouverture.empreinteMotDePasse() == null || ouverture.empreinteMotDePasse().isBlank()) {
            throw new RegleMetierViolee("refus.domaine.identite.compte-sans-empreinte-mot-passe-ouvre",
                    "Un compte sans empreinte de mot de passe ne s'ouvre pas.");
        }

        CompteUtilisateur compte = new CompteUtilisateur(ouverture.identifiant().trim().toLowerCase(),
                ouverture.identifiantMetier(), ouverture.etablissement(),
                ouverture.nomAffichage().trim(), ouverture.roles(),
                ouverture.empreinteMotDePasse(), maintenant);
        compte.motDePasseAChanger = ouverture.motDePasseAChanger();
        return compte;
    }

    /** Reconstitution depuis la persistance. */
    public record EtatPersiste(String empreinteMotDePasse, boolean actif, int echecsConsecutifs,
                               Instant verrouilleJusqua, Instant derniereConnexion,
                               boolean motDePasseAChanger) {
    }

    public static CompteUtilisateur reconstituer(String identifiant, String identifiantMetier,
                                                 IdentifiantEtablissement etablissement,
                                                 String nomAffichage, Set<Role> roles,
                                                 Instant creeA, EtatPersiste persiste) {
        CompteUtilisateur compte = new CompteUtilisateur(identifiant, identifiantMetier,
                etablissement, nomAffichage, roles, persiste.empreinteMotDePasse(), creeA);
        compte.actif = persiste.actif();
        compte.echecsConsecutifs = persiste.echecsConsecutifs();
        compte.verrouilleJusqua = persiste.verrouilleJusqua();
        compte.derniereConnexion = persiste.derniereConnexion();
        compte.motDePasseAChanger = persiste.motDePasseAChanger();
        return compte;
    }

    /**
     * Le compte peut-il ouvrir une session en cet instant ?
     *
     * <p>Le motif n'est volontairement pas rendu : « compte verrouillé » et « mot de passe
     * incorrect » se répondent de la même façon à l'écran, faute de quoi l'énumération des comptes
     * existants devient un jeu d'enfant. Le motif exact, lui, va au journal.
     */
    public boolean peutSeConnecterA(Instant maintenant) {
        return actif && !estVerrouilleA(maintenant);
    }

    public boolean estVerrouilleA(Instant maintenant) {
        return verrouilleJusqua != null && maintenant.isBefore(verrouilleJusqua);
    }

    /** Constate une authentification réussie : les échecs sont oubliés, la date est retenue. */
    public void constaterUneConnexion(Instant maintenant) {
        echecsConsecutifs = 0;
        verrouilleJusqua = null;
        derniereConnexion = maintenant;
    }

    /**
     * Constate un échec, et verrouille au seuil fixé par l'établissement (devis 18.14).
     *
     * <p>Les seuils sont passés plutôt que retenus par le compte : ils appartiennent à
     * l'établissement, qui peut les changer à une date d'effet sans réécrire ses comptes.
     */
    public void constaterUnEchec(Instant maintenant, SeuilsDeVerrouillage seuils) {
        echecsConsecutifs++;
        if (echecsConsecutifs >= seuils.echecs()) {
            verrouilleJusqua = maintenant.plus(seuils.duree());
            echecsConsecutifs = 0;
        }
    }

    /**
     * Change l'empreinte du mot de passe.
     *
     * <p>Lève le drapeau « à changer » : un mot de passe initial distribué par l'administrateur est
     * connu de deux personnes, et il cesse de l'être ici.
     */
    public void changerLeMotDePasse(String nouvelleEmpreinte, Instant maintenant) {
        if (nouvelleEmpreinte == null || nouvelleEmpreinte.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.identite.empreinte-vide-remplace-mot-passe",
                    "Une empreinte vide ne remplace pas un mot de passe.");
        }
        empreinteMotDePasse = nouvelleEmpreinte;
        motDePasseAChanger = false;
        echecsConsecutifs = 0;
        verrouilleJusqua = null;
    }

    public void desactiver() {
        actif = false;
    }

    public void reactiver() {
        actif = true;
        echecsConsecutifs = 0;
        verrouilleJusqua = null;
    }

    public String identifiant() {
        return identifiant;
    }

    public String identifiantMetier() {
        return identifiantMetier;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public String nomAffichage() {
        return nomAffichage;
    }

    public Set<Role> roles() {
        return Set.copyOf(roles);
    }

    public String empreinteMotDePasse() {
        return empreinteMotDePasse;
    }

    public boolean estActif() {
        return actif;
    }

    public int echecsConsecutifs() {
        return echecsConsecutifs;
    }

    public boolean motDePasseAChanger() {
        return motDePasseAChanger;
    }

    public Instant creeA() {
        return creeA;
    }

    public Optional<Instant> verrouilleJusqua() {
        return Optional.ofNullable(verrouilleJusqua);
    }

    public Optional<Instant> derniereConnexion() {
        return Optional.ofNullable(derniereConnexion);
    }
}
