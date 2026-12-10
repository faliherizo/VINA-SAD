package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;

/**
 * Devis 16.12 (ADR-0086) — une instance de production trouve une base de test, de formation ou de développement :
 * elle servirait des données fictives, et peut-être des comptes de démonstration au mot de passe publié.
 */
public class BaseHorsProductionEnProduction extends EnvironnementIncompatible {
    public BaseHorsProductionEnProduction(EmpreinteDEnvironnement empreinte) {
        super("refus.domaine.plateforme.base-hors-production-en-production",
                "Démarrage refusé : cette instance est déclarée « production » (TELESOIN_ENVIRONNEMENT), mais sa base "
                + "porte l'empreinte d'une base de {{nature}} ({{identifiant}}, estampillée le {{estampilleeLe}}). "
                + "Elle peut contenir des données fictives et des "
                + "comptes de démonstration (Devis 16.12, ADR-0086). Pointez TELESOIN_BD_URL vers la base de "
                + "production, ou corrigez TELESOIN_ENVIRONNEMENT si cette instance n'est pas la production; voir "
                + "{{procedure}}.",
                ParametreDeRefus.texte("nature", empreinte.nature().libelle()),
                ParametreDeRefus.texte("identifiant", String.valueOf(empreinte.identifiant())),
                ParametreDeRefus.texte("estampilleeLe", String.valueOf(empreinte.estampilleeLe())),
                ParametreDeRefus.texte("procedure", PROCEDURE));
    }
}
