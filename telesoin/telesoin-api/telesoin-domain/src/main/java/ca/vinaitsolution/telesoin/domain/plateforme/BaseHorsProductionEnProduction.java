package ca.vinaitsolution.telesoin.domain.plateforme;

/**
 * Devis 16.12 (ADR-0086) — une instance de production trouve une base de test, de formation ou de développement :
 * elle servirait des données fictives, et peut-être des comptes de démonstration au mot de passe publié.
 */
public class BaseHorsProductionEnProduction extends EnvironnementIncompatible {
    public BaseHorsProductionEnProduction(EmpreinteDEnvironnement empreinte) {
        super("Démarrage refusé : cette instance est déclarée « production » (TELESOIN_ENVIRONNEMENT), mais sa base "
                + "porte l'empreinte d'une base de " + empreinte.nature().libelle() + " (" + empreinte.identifiant()
                + ", estampillée le " + empreinte.estampilleeLe() + "). Elle peut contenir des données fictives et des "
                + "comptes de démonstration (Devis 16.12, ADR-0086). Pointez TELESOIN_BD_URL vers la base de "
                + "production, ou corrigez TELESOIN_ENVIRONNEMENT si cette instance n'est pas la production; voir "
                + PROCEDURE + ".");
    }
}
