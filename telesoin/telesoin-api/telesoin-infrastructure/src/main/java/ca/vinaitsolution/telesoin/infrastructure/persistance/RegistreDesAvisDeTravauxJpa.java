package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.travaux.AvisDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.RegistreDesAvisDeTravaux;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registre des avis de travaux (Liquibase 231; ADR-0187, ADR-0229), en ajout seul. La table porte l'établissement
 * avisé : la base la cloisonne (ADR-0090), l'export l'emporte et la destruction de fin de contrat l'efface.
 */
@Repository
public class RegistreDesAvisDeTravauxJpa implements RegistreDesAvisDeTravaux {

    private final AvisDeTravauxRepository avis;

    public RegistreDesAvisDeTravauxJpa(AvisDeTravauxRepository avis) {
        this.avis = avis;
    }

    /** Chaque avis prend le rang qui suit le dernier de sa nature pour sa fenêtre, ceux de ce lot compris. */
    @Override
    @Transactional
    public void consigner(List<AvisDeTravaux> lot) {
        for (AvisDeTravaux un : lot) {
            avis.saveAndFlush(AvisDeTravauxJpa.de(un, avis.dernierRang(un.fenetre(), un.nature()) + 1));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvisDeTravaux> de(UUID fenetre) {
        return avis.findByFenetreOrderByNatureAscRangAsc(fenetre).stream().map(AvisDeTravauxJpa::versDomaine).toList();
    }
}
