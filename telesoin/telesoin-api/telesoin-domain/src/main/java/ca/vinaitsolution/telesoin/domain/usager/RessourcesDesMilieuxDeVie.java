package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port des ressources qui peuvent héberger un usager — RPA, RI, RTF… inscrites au répertoire des partenaires —, que
 * le module « usager » déclare et que le module « partenaires » sert s'il est actif dans l'établissement (addenda 1,
 * Q15; critère 8.3; ADR-0172). Sans lui, aucune ressource n'est connue : le milieu se déclare sans ressource.
 */
public interface RessourcesDesMilieuxDeVie {

    /** Les ressources qu'on peut nommer aujourd'hui (actives), par nom. */
    List<RessourceDuMilieuDeVie> proposees(ContexteAutorisation contexte);

    /** Une ressource du répertoire de l'établissement, active ou non : un milieu passé la nomme encore. */
    Optional<RessourceDuMilieuDeVie> ressource(ContexteAutorisation contexte, UUID identifiant);

    /**
     * Une ressource telle que le dossier la nomme.
     *
     * @param adresse son adresse au répertoire, si elle y est inscrite : l'adresse proposée pour le milieu
     */
    record RessourceDuMilieuDeVie(UUID identifiant, String nom, Optional<String> adresse) {

        public RessourceDuMilieuDeVie {
            if (identifiant == null || nom == null || nom.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.usager.ressource-milieu-de-vie-nommee",
                        "Une ressource d'hébergement a un identifiant et un nom.");
            }
            adresse = adresse == null ? Optional.empty() : adresse;
        }
    }
}
