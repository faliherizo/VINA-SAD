package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.plateforme.DepotEmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.EmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.EmpreinteDisparue;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Empreinte d'environnement de la base (Liquibase 126; ADR-0086, ADR-0229) : une seule ligne, posée par la migration
 * en attente de sa nature, estampillée au premier démarrage. Horodatage en UTC.
 *
 * <p>L'estampillage ne touche qu'une ligne encore en attente : deux instances démarrées ensemble sur une base neuve
 * n'inscrivent qu'une empreinte, celle de la première, et la seconde est jugée sur elle.
 */
@Repository
public class DepotEmpreinteDEnvironnementJpa implements DepotEmpreinteDEnvironnement {

    private final EmpreintesDEnvironnementRepository empreintes;

    public DepotEmpreinteDEnvironnementJpa(EmpreintesDEnvironnementRepository empreintes) {
        this.empreintes = empreintes;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<EmpreinteDEnvironnement> lire() {
        List<EmpreinteDEnvironnementJpa> lignes = empreintes.findAll();
        if (lignes.isEmpty()) {
            throw new EmpreinteDisparue();
        }
        return lignes.getFirst().versDomaine();
    }

    @Override
    @Transactional
    public EmpreinteDEnvironnement estampiller(EmpreinteDEnvironnement proposee) {
        empreintes.estampiller(proposee.nature().name(), proposee.identifiant(), proposee.estampilleeLe(),
                proposee.origine());
        return lire().orElseThrow();
    }
}
