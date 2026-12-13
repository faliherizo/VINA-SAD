package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.PaquetScelle;
import ca.vinaitsolution.telesoin.domain.conservation.RapportDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.RapportDEpuration.Resultat;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Les rapports d'exécution des épurations et leurs lignes filles — résultats à leur rang, éléments effacés dans leur
 * ordre (Liquibase 082, 131 et 132; ADR-0091, ADR-0092; ADR-0229), en ajout seul. {@link DepotEpurationsJpa} les écrit
 * et les relit par ici; les transactions sont les siennes.
 */
@Component
class RapportsDesEpurations {

    private final RapportsDEpurationRepository rapports;
    private final ResultatsDEpurationRepository resultats;
    private final ElementsEffacesDEpurationRepository effaces;
    private final ArchivesRepository archives;

    RapportsDesEpurations(RapportsDEpurationRepository rapports, ResultatsDEpurationRepository resultats,
                          ElementsEffacesDEpurationRepository effaces, ArchivesRepository archives) {
        this.rapports = rapports;
        this.resultats = resultats;
        this.effaces = effaces;
        this.archives = archives;
    }

    void consigner(RapportDEpuration rapport) {
        String etablissement = rapport.etablissement().code();
        rapports.saveAndFlush(RapportDEpurationJpa.de(rapport));
        List<ResultatDEpurationJpa> lesResultats = new ArrayList<>();
        List<ElementEffaceDEpurationJpa> lesEffaces = new ArrayList<>();
        for (Resultat resultat : rapport.resultats()) {
            lesResultats.add(ResultatDEpurationJpa.de(rapport.proposition(), etablissement, resultat));
            List<UUID> elements = resultat.effaces();
            for (int ordre = 1; ordre <= elements.size(); ordre++) {
                lesEffaces.add(ElementEffaceDEpurationJpa.de(rapport.proposition(), resultat.rang(), ordre,
                        etablissement, elements.get(ordre - 1)));
            }
        }
        resultats.saveAllAndFlush(lesResultats);
        effaces.saveAllAndFlush(lesEffaces);
    }

    Optional<RapportDEpuration> rapport(IdentifiantEtablissement etablissement, UUID proposition) {
        String code = etablissement.code();
        return rapports.findByEtablissementAndProposition(code, proposition).map(rapport -> {
            Map<Integer, List<UUID>> effacesParRang = effaces
                    .findByEtablissementAndPropositionOrderByRangAscOrdreAsc(code, proposition).stream()
                    .collect(Collectors.groupingBy(ElementEffaceDEpurationJpa::rang,
                            Collectors.mapping(ElementEffaceDEpurationJpa::element, Collectors.toList())));
            return rapport.versDomaine(resultats.findByEtablissementAndPropositionOrderByRangAsc(code, proposition)
                    .stream().map(resultat -> resultat.versDomaine(effacesParRang.getOrDefault(resultat.rang(),
                            List.of()), paquet(code, proposition, resultat))).toList());
        });
    }

    /** Le paquet d'un dossier archivé (ADR-0092) : inscrit au registre des archives sous le même rang. */
    private Optional<PaquetScelle> paquet(String etablissement, UUID proposition, ResultatDEpurationJpa resultat) {
        if (!resultat.estUnArchivage()) {
            return Optional.empty();
        }
        return archives.findByEtablissementAndPropositionAndRang(etablissement, proposition, resultat.rang())
                .map(DossierArchiveJpa::paquet);
    }
}
