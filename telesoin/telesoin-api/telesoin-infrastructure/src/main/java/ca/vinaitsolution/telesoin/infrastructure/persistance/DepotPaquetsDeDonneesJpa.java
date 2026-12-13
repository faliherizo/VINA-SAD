package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.donnees.DepotPaquetsDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.FichierDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.PaquetDeDonnees;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Preuves des paquets produits (FONC-T07; ADR-0229) : ajout seul, comme le journal — une preuve qu'on pourrait
 * réécrire ne prouverait rien. Un paquet chiffré (ADR-0083) garde aussi la clé de son destinataire et l'empreinte du
 * fichier chiffré remis.
 */
@Repository
public class DepotPaquetsDeDonneesJpa implements DepotPaquetsDeDonnees {

    private final PaquetsDeDonneesRepository paquets;
    private final FichiersDesPaquetsRepository fichiers;

    public DepotPaquetsDeDonneesJpa(PaquetsDeDonneesRepository paquets, FichiersDesPaquetsRepository fichiers) {
        this.paquets = paquets;
        this.fichiers = fichiers;
    }

    @Override
    @Transactional
    public void enregistrer(PaquetDeDonnees paquet) {
        UUID identifiant = paquet.entete().identifiant();
        paquets.saveAndFlush(PaquetDeDonneesJpa.de(paquet));
        fichiers.saveAllAndFlush(paquet.contenu().fichiers().stream()
                .map(fichier -> FichierDuPaquetJpa.de(identifiant, fichier)).toList());
    }

    /* Les fichiers de l'établissement en une requête, plutôt qu'une par paquet. */
    @Override
    @Transactional(readOnly = true)
    public List<PaquetDeDonnees> lister(IdentifiantEtablissement etablissement) {
        Map<UUID, List<FichierDuPaquet>> fichiersParPaquet = fichiers.deLEtablissement(etablissement.code()).stream()
                .collect(Collectors.groupingBy(FichierDuPaquetJpa::paquet,
                        Collectors.mapping(FichierDuPaquetJpa::versDomaine, Collectors.toList())));
        return paquets.findByEtablissementOrderByProduitADesc(etablissement.code()).stream()
                .map(paquet -> paquet.versDomaine(fichiersParPaquet.getOrDefault(paquet.getId(), List.of()))).toList();
    }
}
