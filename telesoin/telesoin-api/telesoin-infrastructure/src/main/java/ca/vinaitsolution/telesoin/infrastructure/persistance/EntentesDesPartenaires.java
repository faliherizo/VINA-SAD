package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Les ententes conclues avec les partenaires et les services qu'elles couvrent (critère 8.2; Liquibase 092;
 * ADR-0229), en ajout seul. {@link DepotPartenairesJpa} les écrit et les relit par ici; les transactions sont les
 * siennes.
 */
@Component
class EntentesDesPartenaires {

    private final EntentesDePartenariatRepository ententes;
    private final ServicesDEntentesRepository services;

    EntentesDesPartenaires(EntentesDePartenariatRepository ententes, ServicesDEntentesRepository services) {
        this.ententes = ententes;
        this.services = services;
    }

    /** Inscrit l'entente, puis chacun de ses services. */
    void inscrire(EntenteDePartenariat entente) {
        ententes.saveAndFlush(EntenteDePartenariatJpa.de(entente));
        List<ServiceDEntenteJpa> lignes = new ArrayList<>();
        for (IdentifiantValeur service : entente.services()) {
            lignes.add(ServiceDEntenteJpa.de(entente.identifiant(), entente.etablissement().code(), service,
                    lignes.size() + 1));
        }
        services.saveAll(lignes);
    }

    /** Les ententes du partenaire, les plus récentes d'abord, chacune avec ses services. */
    List<EntenteDePartenariat> duPartenaire(String etablissement, UUID partenaire) {
        Map<UUID, Set<IdentifiantValeur>> parEntente = new HashMap<>();
        services.duPartenaire(etablissement, partenaire).forEach(service -> parEntente
                .computeIfAbsent(service.entente(), cle -> new HashSet<>()).add(service.service()));
        return ententes.findByEtablissementAndPartenaireOrderByDebutDescInscriteLeDesc(etablissement, partenaire)
                .stream().map(entente -> entente.versDomaine(parEntente.getOrDefault(entente.getId(), Set.of())))
                .toList();
    }
}
