package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.identite.DepotSecondsFacteurs;
import ca.vinaitsolution.telesoin.domain.identite.FournisseurDIdentite;
import ca.vinaitsolution.telesoin.domain.identite.GenerateurDEtat;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Connexion par un fournisseur d'identité de l'établissement.
 *
 * <p><strong>Aucun compte n'est créé ici.</strong> Le fournisseur atteste d'un identifiant ; si
 * aucun compte de la plateforme ne lui correspond, la connexion échoue. Provisionner à la volée
 * paraîtrait commode et serait grave : quiconque figure dans l'annuaire de l'établissement — un
 * stagiaire, un sous-traitant, un compte de service — entrerait alors dans un outil qui donne accès
 * à des dossiers de santé, sans que personne n'ait décidé de l'y admettre.
 *
 * <p><strong>Les rôles ne viennent jamais du jeton.</strong> Ils viennent du compte. Un groupe
 * renommé dans l'annuaire ne doit pas ouvrir ni fermer des dossiers ici.
 *
 * <p><strong>Le second facteur local reste exigé s'il est actif.</strong> Le fournisseur a
 * peut-être demandé un second facteur de son côté ; nous n'en avons aucune preuve exploitable, et
 * une preuve que l'on ne vérifie pas ne vaut rien. Lever le facteur sur la foi d'une fédération
 * offrirait un contournement : il suffirait d'ouvrir une session par ce chemin.
 */
public class SeConnecterParFederation {

    private final FournisseurDIdentite fournisseur;
    private final GenerateurDEtat generateurDEtat;
    private final DepotComptes depotComptes;
    private final DepotEtablissements depotEtablissements;
    private final DepotSecondsFacteurs depotFacteurs;
    private final OuvrirUneSession ouvrirUneSession;
    private final Clock horloge;

    public SeConnecterParFederation(FournisseurDIdentite fournisseur,
                                    GenerateurDEtat generateurDEtat, DepotComptes depotComptes,
                                    DepotEtablissements depotEtablissements,
                                    DepotSecondsFacteurs depotFacteurs,
                                    OuvrirUneSession ouvrirUneSession, Clock horloge) {
        this.fournisseur = fournisseur;
        this.generateurDEtat = generateurDEtat;
        this.depotComptes = depotComptes;
        this.depotEtablissements = depotEtablissements;
        this.depotFacteurs = depotFacteurs;
        this.ouvrirUneSession = ouvrirUneSession;
        this.horloge = horloge;
    }

    /** Ce que l'écran de connexion affiche — ou n'affiche pas, faute de fédération configurée. */
    public record Offre(boolean disponible, String libelle) {
    }

    public Offre offre() {
        return new Offre(fournisseur.estConfigure(), fournisseur.libelle());
    }

    /** Où envoyer la personne, et l'état à retenir le temps de l'aller-retour. */
    public record Depart(String adresse, String etat) {
    }

    public Depart commencer() {
        if (!fournisseur.estConfigure()) {
            throw new AccesRefuse("Aucun fournisseur d'identité n'est configuré.");
        }
        String etat = generateurDEtat.etat();
        return new Depart(fournisseur.adresseDAutorisation(etat), etat);
    }

    /**
     * Retour du fournisseur.
     *
     * <p>L'état attendu vient de la session côté serveur, jamais de la requête : le comparer à
     * lui-même ne prouverait rien.
     *
     * <p>Le refus est indifférencié, comme pour le mot de passe. « Aucun compte ne correspond »
     * dirait à qui essaie quels comptes de l'annuaire ont accès à la plateforme.
     */
    public OuvrirUneSession.PremiereEtape achever(String code, String etatRecu,
                                                  String etatAttendu) {
        if (!fournisseur.estConfigure()) {
            throw refus();
        }
        if (etatAttendu == null || etatAttendu.isBlank() || !etatAttendu.equals(etatRecu)) {
            // Sans cette liaison, un tiers ferait aboutir chez nous une autorisation obtenue
            // ailleurs, et une session s'ouvrirait sans que personne ne l'ait demandée depuis cet
            // appareil.
            throw refus();
        }
        if (code == null || code.isBlank()) {
            throw refus();
        }

        String atteste = fournisseur.identifiantAtteste(code, etatRecu).orElseThrow(
                SeConnecterParFederation::refus);

        Instant maintenant = horloge.instant();
        Optional<CompteUtilisateur> trouve = depotComptes.parIdentifiantDeConnexion(
                atteste.trim().toLowerCase());
        if (trouve.isEmpty()) {
            throw refus();
        }

        CompteUtilisateur compte = trouve.get();
        if (!compte.peutSeConnecterA(maintenant)) {
            // Un compte désactivé ou verrouillé le reste, quelle que soit la porte empruntée.
            // Sinon la fédération deviendrait le moyen de contourner la désactivation.
            throw refus();
        }

        Etablissement etablissement = depotEtablissements.parIdentifiant(compte.etablissement())
                .orElseThrow(SeConnecterParFederation::refus);
        if (!etablissement.actif()) {
            throw refus();
        }

        boolean facteurExige = depotFacteurs.parCompte(compte.identifiant())
                .map(facteur -> facteur.estActif())
                .orElse(false);
        if (facteurExige) {
            return new OuvrirUneSession.PremiereEtape(null, true, compte.identifiant());
        }
        return new OuvrirUneSession.PremiereEtape(
                ouvrirUneSession.ouvrirPourDeBon(compte, etablissement, maintenant), false,
                compte.identifiant());
    }

    private static AccesRefuse refus() {
        return new AccesRefuse("Connexion refusée par le fournisseur d'identité.");
    }
}
