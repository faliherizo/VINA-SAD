package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;

/**
 * Devis 16.12 (ADR-0086) — une instance de test, de formation ou de développement trouve une base marquée
 * production : une sauvegarde de production a été restaurée hors de la production. Elle reste inutilisable tant
 * que la procédure ne l'a pas anonymisée, puis ré-estampillée.
 */
public class BaseDeProductionHorsDeLaProduction extends EnvironnementIncompatible {
    public BaseDeProductionHorsDeLaProduction(NatureDEnvironnement declaree, EmpreinteDEnvironnement empreinte) {
        super("refus.domaine.plateforme.base-de-production-hors-de-la-production",
                "Démarrage refusé : cette instance est déclarée « {{declaree}} » (TELESOIN_ENVIRONNEMENT), "
                + "mais sa base porte l'empreinte d'une base de production ({{identifiant}}, estampillée le "
                + "{{estampilleeLe}}). Une sauvegarde de production a été "
                + "restaurée hors de la production : ses renseignements réels n'ont rien à faire ici (Devis 16.12, "
                + "ADR-0086). Restaurez une base de {{declaree}}, ou faites anonymiser cette copie et "
                + "ré-estampiller par la personne autorisée, selon la procédure {{procedure}}.",
                ParametreDeRefus.texte("declaree", declaree.libelle()),
                ParametreDeRefus.texte("identifiant", String.valueOf(empreinte.identifiant())),
                ParametreDeRefus.texte("estampilleeLe", String.valueOf(empreinte.estampilleeLe())),
                ParametreDeRefus.texte("procedure", PROCEDURE));
    }
}
