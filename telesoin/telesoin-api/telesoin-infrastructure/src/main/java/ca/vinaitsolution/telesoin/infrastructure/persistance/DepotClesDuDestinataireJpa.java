package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.CleEnregistree;
import ca.vinaitsolution.telesoin.domain.donnees.DepotClesDuDestinataire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registre des clés du destinataire (Liquibase 124, ADR-0083; ADR-0229) : ajout seul, la plus récente en vigueur. Une
 * clé remplacée reste au registre : on doit pouvoir dire, des années plus tard, pour quelle clé un paquet a été chiffré.
 */
@Repository
public class DepotClesDuDestinataireJpa implements DepotClesDuDestinataire {

    private final ClesDuDestinataireRepository cles;
    private final Supplier<UUID> identifiants;

    @Autowired
    public DepotClesDuDestinataireJpa(ClesDuDestinataireRepository cles) {
        this(cles, UUID::randomUUID);
    }

    DepotClesDuDestinataireJpa(ClesDuDestinataireRepository cles, Supplier<UUID> identifiants) {
        this.cles = cles;
        this.identifiants = identifiants;
    }

    @Override
    @Transactional
    public void enregistrer(CleEnregistree enregistree) {
        cles.saveAndFlush(CleDuDestinataireJpa.de(identifiants.get(), enregistree));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CleEnregistree> enVigueur(IdentifiantEtablissement etablissement) {
        return cles.findFirstByEtablissementOrderByEnregistreeADescIdAsc(etablissement.code())
                .map(CleDuDestinataireJpa::versDomaine);
    }
}
