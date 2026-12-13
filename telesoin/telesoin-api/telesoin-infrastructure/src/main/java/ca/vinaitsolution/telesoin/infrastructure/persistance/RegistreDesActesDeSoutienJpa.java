package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.soutien.ActeDuSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.RegistreDesActesDeSoutien;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Actes faits sous un accès de soutien (critère 16.7, Liquibase 083; ADR-0037, ADR-0229), en ajout seul. */
@Repository
public class RegistreDesActesDeSoutienJpa implements RegistreDesActesDeSoutien {

    private final ActesSousAccesDeSoutienRepository actes;

    public RegistreDesActesDeSoutienJpa(ActesSousAccesDeSoutienRepository actes) {
        this.actes = actes;
    }

    @Override
    @Transactional
    public void consigner(ActeDuSoutien acte) {
        actes.saveAndFlush(ActeSousAccesDeSoutienJpa.de(acte));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ActeDuSoutien> de(IdentifiantEtablissement etablissement, UUID acces) {
        return actes.de(etablissement.code(), acces).stream().map(ActeSousAccesDeSoutienJpa::versDomaine).toList();
    }
}
