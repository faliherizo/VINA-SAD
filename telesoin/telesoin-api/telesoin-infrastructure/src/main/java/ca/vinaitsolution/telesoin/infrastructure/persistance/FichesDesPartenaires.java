package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.FicheDuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Responsable;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Les versions des fiches des partenaires et leurs lignes filles — territoires, services, responsables à leur rang
 * (critère 8.1; Liquibase 092; ADR-0229), en ajout seul. {@link DepotPartenairesJpa} les écrit et les relit par ici;
 * les transactions sont les siennes.
 */
@Component
class FichesDesPartenaires {

    private final VersionsDePartenairesRepository versions;
    private final TerritoiresDePartenairesRepository territoires;
    private final ServicesDePartenairesRepository services;
    private final ResponsablesDePartenairesRepository responsables;

    FichesDesPartenaires(VersionsDePartenairesRepository versions, TerritoiresDePartenairesRepository territoires,
                         ServicesDePartenairesRepository services, ResponsablesDePartenairesRepository responsables) {
        this.versions = versions;
        this.territoires = territoires;
        this.services = services;
        this.responsables = responsables;
    }

    /**
     * Écrit la version et ses lignes, sauf si une version de ce rang existe déjà : rien n'est alors écrit. L'appelant
     * tient le verrou du partenaire, qui départage deux écritures simultanées.
     */
    boolean ecrire(UUID partenaire, IdentifiantEtablissement etablissement, Partenaire.Version version) {
        if (versions.existsByPartenaireAndNumero(partenaire, version.numero())) {
            return false;
        }
        VersionDePartenaireJpa ecrite = versions.saveAndFlush(VersionDePartenaireJpa.de(partenaire, etablissement,
                version));
        UUID id = ecrite.getId();
        String etab = etablissement.code();
        FicheDuPartenaire fiche = version.fiche();
        List<TerritoireDePartenaireJpa> lesTerritoires = new ArrayList<>();
        fiche.territoires().forEach(territoire -> lesTerritoires.add(TerritoireDePartenaireJpa.de(id, etab, territoire,
                lesTerritoires.size() + 1)));
        territoires.saveAll(lesTerritoires);
        List<ServiceDePartenaireJpa> lesServices = new ArrayList<>();
        fiche.services().forEach(service -> lesServices.add(ServiceDePartenaireJpa.de(id, etab, service,
                lesServices.size() + 1)));
        services.saveAll(lesServices);
        List<ResponsableDePartenaireJpa> lesResponsables = new ArrayList<>();
        fiche.responsables().forEach(responsable -> lesResponsables.add(ResponsableDePartenaireJpa.de(id, etab,
                responsable, lesResponsables.size() + 1)));
        responsables.saveAll(lesResponsables);
        return true;
    }

    /**
     * Les partenaires de l'établissement — ou ce seul partenaire, s'il est nommé — chacun avec toutes ses versions,
     * rangées.
     */
    List<Partenaire> lire(IdentifiantEtablissement etablissement, UUID partenaire) {
        String etab = etablissement.code();
        List<VersionDePartenaireJpa> lues = partenaire == null
                ? versions.findByEtablissementOrderByPartenaireAscNumeroAsc(etab)
                : versions.findByEtablissementAndPartenaireOrderByNumeroAsc(etab, partenaire);
        Map<UUID, Set<String>> lesTerritoires = new HashMap<>();
        territoires.desVersions(etab, partenaire).forEach(ligne -> lesTerritoires
                .computeIfAbsent(ligne.version(), cle -> new HashSet<>()).add(ligne.territoire()));
        Map<UUID, Set<IdentifiantValeur>> lesServices = new HashMap<>();
        services.desVersions(etab, partenaire).forEach(ligne -> lesServices
                .computeIfAbsent(ligne.version(), cle -> new HashSet<>()).add(ligne.service()));
        Map<UUID, List<Responsable>> lesResponsables = new HashMap<>();
        responsables.desVersions(etab, partenaire).forEach(ligne -> lesResponsables
                .computeIfAbsent(ligne.version(), cle -> new ArrayList<>()).add(ligne.versDomaine()));
        Map<UUID, List<Partenaire.Version>> parPartenaire = new LinkedHashMap<>();
        for (VersionDePartenaireJpa version : lues) {
            parPartenaire.computeIfAbsent(version.partenaire(), cle -> new ArrayList<>()).add(version.versDomaine(
                    lesTerritoires.getOrDefault(version.getId(), Set.of()),
                    lesServices.getOrDefault(version.getId(), Set.of()),
                    lesResponsables.getOrDefault(version.getId(), List.of())));
        }
        return parPartenaire.entrySet().stream()
                .map(entree -> new Partenaire(entree.getKey(), etablissement, entree.getValue())).toList();
    }
}
