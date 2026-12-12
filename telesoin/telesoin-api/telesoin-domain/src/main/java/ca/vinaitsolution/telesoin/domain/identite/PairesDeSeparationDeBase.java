package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions.Paire;
import java.util.List;

/**
 * Critère 18.8 du Devis (US-627, ADR-0237) — les paires de permissions que la plateforme déclare incompatibles pour
 * tout établissement qu'elle inscrit : le paramétrage de base de la séparation des tâches.
 *
 * <p>Ce ne sont pas des règles codées : une fois déclarées, elles sont des règles de l'établissement comme les
 * autres, qu'il lève ou complète à l'écran « Séparation des tâches » sans livraison. Aucune n'est réunie par un rôle
 * de départ ({@code ParametrageDeBaseTest} le vérifie) : elles ne restreignent que le cumul de rôles d'une même
 * personne, là où le risque est réel — composer ses propres droits puis extraire, ou gérer les comptes et écrire au
 * dossier de santé.
 */
public final class PairesDeSeparationDeBase {

    /** Les paires livrées, dans l'ordre où elles se déclarent. */
    public static final List<Paire> PAIRES = List.of(
            new Paire("identite.roles.administrer", "rapports.donnees.extraire",
                    "Paramétrage de base (critère 18.8) : qui compose les rôles ne s'accorde pas aussi l'extraction "
                            + "des données de l'établissement."),
            new Paire("identite.comptes.gerer", "dossier-sante.dossier.consigner",
                    "Paramétrage de base (critère 18.8) : qui gère les comptes n'écrit pas au dossier de santé."));

    private PairesDeSeparationDeBase() {
    }
}
