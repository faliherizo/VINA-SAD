package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.identite.GenerateurDeSecret;
import ca.vinaitsolution.telesoin.domain.identite.PolitiqueDAuthentification;
import ca.vinaitsolution.telesoin.domain.identite.SecondFacteur;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;

/**
 * Second facteur d'un compte : l'inscrire, le confirmer, le retirer.
 *
 * <p>Chacun gère <strong>le sien</strong>, et personne d'autre. C'est la règle qui fait tenir le
 * dispositif : un administrateur capable d'inscrire un second facteur sur le compte d'autrui
 * pourrait s'y substituer, et le facteur ne protégerait plus que contre les inconnus. Il peut en
 * revanche le <em>retirer</em> — le téléphone perdu est le cas ordinaire — et ce retrait est tracé.
 */
public class GererLeSecondFacteur {

    private final DepotSecondsFacteurs depotFacteurs;
    private final CalculTotp calcul;
    private final GenerateurDeSecret generateur;
    private final EmpreinteMotDePasse empreintes;
    private final Clock horloge;

    public GererLeSecondFacteur(DepotSecondsFacteurs depotFacteurs, CalculTotp calcul,
                                GenerateurDeSecret generateur, EmpreinteMotDePasse empreintes,
                                Clock horloge) {
        this.depotFacteurs = depotFacteurs;
        this.calcul = calcul;
        this.generateur = generateur;
        this.empreintes = empreintes;
        this.horloge = horloge;
    }

    /** Ce que l'écran d'inscription affiche : le secret, et l'adresse que lit un code graphique. */
    public record Amorce(String secret, String adresseOtpauth) {
    }

    public record EtatDuFacteur(boolean configure, boolean actif, int codesDeSecoursRestants) {
    }

    public EtatDuFacteur etat(ContexteAutorisation contexte) {
        return depotFacteurs.parCompte(contexte.identifiantUtilisateur())
                .map(facteur -> new EtatDuFacteur(true, facteur.estActif(),
                        facteur.codesDeSecoursRestants()))
                .orElseGet(() -> new EtatDuFacteur(false, false, 0));
    }

    /**
     * Amorce l'inscription : un secret est engendré, rien n'est encore exigé à la connexion.
     *
     * <p>Réamorcer écrase une amorce non confirmée, et c'est voulu : on recommence parce que le
     * premier essai a échoué — application refermée, code mal recopié. Un facteur <em>actif</em>,
     * lui, ne se réamorce pas : il faudrait d'abord le retirer, ce qui est un geste tracé.
     */
    @Journalise(ActeJournalise.CONFIGURER_LE_SECOND_FACTEUR)
    public Amorce amorcer(ContexteAutorisation contexte) {
        String compte = contexte.identifiantUtilisateur();
        depotFacteurs.parCompte(compte).ifPresent(existant -> {
            if (existant.estActif()) {
                throw new AccesRefuse(
                        "refus.application.identite.second-facteur-deja-actif-compte-retirez-avant", "Un second facteur est déjà actif sur ce compte. Retirez-le avant d'en "
                                + "inscrire un autre.");
            }
        });

        SecondFacteur facteur = SecondFacteur.amorcer(compte, generateur.secretTotp());
        depotFacteurs.enregistrer(facteur);
        return new Amorce(facteur.secret(), adresseOtpauth(compte, facteur.secret()));
    }

    /** Confirme l'amorce et rend les codes de secours — une seule fois, ils ne se relisent pas. */
    @Journalise(ActeJournalise.CONFIGURER_LE_SECOND_FACTEUR)
    public List<String> confirmer(ContexteAutorisation contexte, String code) {
        SecondFacteur facteur = exigerLeFacteur(contexte.identifiantUtilisateur());
        List<String> secours = facteur.confirmer(code, calcul, generateur, empreintes,
                horloge.instant());
        depotFacteurs.enregistrer(facteur);
        return secours;
    }

    @Journalise(ActeJournalise.CONFIGURER_LE_SECOND_FACTEUR)
    public List<String> renouvelerLesCodesDeSecours(ContexteAutorisation contexte) {
        SecondFacteur facteur = exigerLeFacteur(contexte.identifiantUtilisateur());
        List<String> secours = facteur.renouvelerLesCodesDeSecours(generateur, empreintes);
        depotFacteurs.enregistrer(facteur);
        return secours;
    }

    /** Retrait par la personne elle-même. */
    @Journalise(ActeJournalise.RETIRER_LE_SECOND_FACTEUR)
    public void retirer(ContexteAutorisation contexte) {
        // Devis 18.5 : imposé au compte privilégié, le facteur ne se retire pas de soi-même. Seule
        // l'administration peut le réinitialiser (appareil perdu), et le compte devra alors en
        // enrôler un nouveau à sa connexion suivante.
        if (PolitiqueDAuthentification.imposeLeSecondFacteur(contexte.roles(), false)) {
            throw new AccesRefuse("refus.application.identite.second-facteur-impose-votre-compte-peut-etre",
                    "Le second facteur est imposé à votre compte : il ne peut pas être retiré.");
        }
        exigerLeFacteur(contexte.identifiantUtilisateur());
        depotFacteurs.retirer(contexte.identifiantUtilisateur());
    }

    /**
     * Retrait par l'administration — le téléphone perdu, cassé, ou la personne partie.
     *
     * <p>Le geste est nécessaire : sans lui, un appareil perdu enfermerait quelqu'un hors de son
     * compte pour toujours. Il est aussi le point faible du dispositif, puisqu'il ramène le compte
     * au mot de passe seul. D'où la journalisation, et d'où le fait qu'il ne permette pas
     * d'<em>inscrire</em> un facteur à la place d'autrui.
     */
    @Journalise(ActeJournalise.RETIRER_LE_SECOND_FACTEUR)
    public void retirerPourAutrui(ContexteAutorisation contexte, String identifiantCompte) {
        exigerLAdministrationDesComptes(contexte);
        exigerLeFacteur(identifiantCompte);
        depotFacteurs.retirer(identifiantCompte);
    }

    private SecondFacteur exigerLeFacteur(String compte) {
        return depotFacteurs.parCompte(compte)
                .orElseThrow(() -> new AccesRefuse("refus.application.identite.aucun-second-facteur-inscrit",
                        "Aucun second facteur n'est inscrit."));
    }

    /**
     * Adresse {@code otpauth://}, telle que la lisent les applications d'authentification.
     *
     * <p>L'émetteur y figure : sans lui, la personne verrait « inf.tremblay » dans une liste de
     * douze comptes sans savoir de quel service il s'agit — et supprimerait le mauvais le jour où
     * elle fera le ménage.
     */
    private static String adresseOtpauth(String compte, String secret) {
        String emetteur = URLEncoder.encode("VINA TÉLÉSOIN", StandardCharsets.UTF_8);
        return "otpauth://totp/%s:%s?secret=%s&issuer=%s&period=%d&digits=6".formatted(
                emetteur, URLEncoder.encode(compte, StandardCharsets.UTF_8), secret, emetteur,
                CalculTotp.SECONDES_PAR_PAS);
    }

    /**
     * L'exploitation agit hors de tout rôle d'établissement (ADR-0007) : ses permissions ne sont
     * jamais résolues, elle décide donc par son rôle codé. Pour un établissement, c'est la
     * permission de gérer les comptes qui ouvre ce geste — un rôle personnalisé peut la porter.
     */
    private static void exigerLAdministrationDesComptes(ContexteAutorisation contexte) {
        if (!contexte.possede(Role.ROLE_TS_SUPER_ADMIN)) {
            contexte.exigerPermission("identite.comptes.gerer", Role.ROLE_TS_ADMINISTRATION);
        }
    }
}
