package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;

/** Registre des clés du destinataire, cloisonné par établissement; ajout seul. */
public interface DepotClesDuDestinataire {

    void enregistrer(CleEnregistree cle);

    /** La dernière enregistrée, ou rien : l'archive part alors en clair. */
    Optional<CleEnregistree> enVigueur(IdentifiantEtablissement etablissement);
}
