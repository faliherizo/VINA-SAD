package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.FaitsDUnePiece;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDeLUsager;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lit les dates dont courent les durées de conservation (ADR-0036; ADR-0229) : inscription, dernière activité, fin du
 * dernier épisode. Rien d'autre du dossier n'est lu, et rien n'est rendu qu'un identifiant technique et des dates.
 *
 * <p>La dernière activité est le plus récent de : l'inscription, la dernière modification de la fiche, la dernière
 * entrée du journal d'utilisation qui désigne l'usager — consultations comprises, puisqu'un dossier qu'on consulte sert
 * encore. Les gestes de la conservation elle-même (poser ou lever un gel, relire le paquet d'un dossier archivé,
 * ADR-0092) n'en sont pas : geler un dossier ou en relire l'archive ne doit pas en repousser l'échéance.
 */
@Component
public class FaitsDeConservationJpa implements FaitsDeConservation {

    private static final Set<ActeJournalise> GESTES_DE_LA_CONSERVATION = Set.of(ActeJournalise.POSER_UN_GEL,
            ActeJournalise.LEVER_UN_GEL, ActeJournalise.TELECHARGER_UNE_ARCHIVE);

    private final FaitsDeConservationRepository faits;
    private final RetenueDuJournalRepository retenue;

    public FaitsDeConservationJpa(FaitsDeConservationRepository faits, RetenueDuJournalRepository retenue) {
        this.faits = faits;
        this.retenue = retenue;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FaitsDeLUsager> usagers(IdentifiantEtablissement etablissement) {
        return faits.usagers(etablissement.code(), GESTES_DE_LA_CONSERVATION).stream()
                .map(FaitsLusDeLUsager::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean usagerPresent(IdentifiantEtablissement etablissement, UUID usager) {
        return faits.existsByEtablissementAndIdentifiant(etablissement.code(), usager);
    }

    /**
     * ADR-0091 : de chaque pièce jointe, l'identifiant, l'usager, la catégorie (et son code) et le dépôt; ni titre ni
     * nom de fichier. Les pièces retirées en sont : retirées du dossier courant, elles y restent conservées.
     */
    @Override
    @Transactional(readOnly = true)
    public List<FaitsDUnePiece> piecesJointes(IdentifiantEtablissement etablissement) {
        return faits.piecesJointes(etablissement.code()).stream().map(PieceConservee::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public long entreesDuJournalAvant(IdentifiantEtablissement etablissement, Instant avant, Set<UUID> geles) {
        String code = etablissement.code();
        return faits.entreesDuJournalAvant(code, avant, retenue.premierRang(code, geles),
                ClauseInJamaisVide.ouAucune(geles));
    }
}
