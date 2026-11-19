package ca.vinaitsolution.telesoin.domain.soutien;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.UUID;

/** Port du registre des actes faits sous un accès de soutien, en ajout seul. */
public interface RegistreDesActesDeSoutien {

    void consigner(ActeDuSoutien acte);

    /** Les actes faits sous cet accès de cet établissement, du plus récent au plus ancien. */
    List<ActeDuSoutien> de(IdentifiantEtablissement etablissement, UUID acces);
}
