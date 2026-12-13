package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartagesDePieces;
import ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pièces jointes ouvertes aux partenaires (critères 8.2 et 8.4; ADR-0080, Liquibase 121; ADR-0229), en ajout seul :
 * un second retrait du même partage est refusé par la clé primaire de la base.
 */
@Repository
public class DepotPartagesDePiecesJpa implements DepotPartagesDePieces {

    private final PartagesDePiecesRepository partages;
    private final RetraitsDePartagesDePiecesRepository retraits;

    public DepotPartagesDePiecesJpa(PartagesDePiecesRepository partages,
                                    RetraitsDePartagesDePiecesRepository retraits) {
        this.partages = partages;
        this.retraits = retraits;
    }

    @Override
    @Transactional
    public void ajouter(PartageDePiece partage) {
        partages.saveAndFlush(PartageDePieceJpa.de(partage));
    }

    @Override
    @Transactional
    public void retirer(PartageDePiece retire) {
        retraits.saveAndFlush(RetraitDePartageDePieceJpa.de(retire));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PartageDePiece> partage(ContexteAutorisation contexte, UUID identifiant) {
        return partages.partage(contexte.etablissement().code(), identifiant).stream().findFirst()
                .map(lu -> lu.partage().versDomaine(lu.retrait()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PartageDePiece> desMandats(ContexteAutorisation contexte, Collection<UUID> mandats) {
        if (mandats.isEmpty()) {
            return List.of();
        }
        return partages.desMandats(contexte.etablissement().code(), mandats).stream()
                .map(lu -> lu.partage().versDomaine(lu.retrait())).toList();
    }
}
