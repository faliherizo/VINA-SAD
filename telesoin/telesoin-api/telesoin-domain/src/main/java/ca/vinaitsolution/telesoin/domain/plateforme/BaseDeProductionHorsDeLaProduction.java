package ca.vinaitsolution.telesoin.domain.plateforme;

/**
 * Devis 16.12 (ADR-0086) — une instance de test, de formation ou de développement trouve une base marquée
 * production : une sauvegarde de production a été restaurée hors de la production. Elle reste inutilisable tant
 * que la procédure ne l'a pas anonymisée, puis ré-estampillée.
 */
public class BaseDeProductionHorsDeLaProduction extends EnvironnementIncompatible {
    public BaseDeProductionHorsDeLaProduction(NatureDEnvironnement declaree, EmpreinteDEnvironnement empreinte) {
        super("Démarrage refusé : cette instance est déclarée « " + declaree.libelle() + " » (TELESOIN_ENVIRONNEMENT), "
                + "mais sa base porte l'empreinte d'une base de production (" + empreinte.identifiant()
                + ", estampillée le " + empreinte.estampilleeLe() + "). Une sauvegarde de production a été "
                + "restaurée hors de la production : ses renseignements réels n'ont rien à faire ici (Devis 16.12, "
                + "ADR-0086). Restaurez une base de " + declaree.libelle() + ", ou faites anonymiser cette copie et "
                + "ré-estampiller par la personne autorisée, selon la procédure " + PROCEDURE + ".");
    }
}
