package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/** Port de l'historique des moteurs d'IA retenus par chaque établissement, en ajout seul. */
public interface DepotChoixDesMoteursIa {

    ChoixDesMoteursIa de(IdentifiantEtablissement etablissement);

    void ajouter(IdentifiantEtablissement etablissement, ChoixDeMoteurIa choix);
}
