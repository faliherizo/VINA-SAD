package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;

/**
 * Ce que la production du paquet a effectivement écrit : ses fichiers, la version du schéma lue,
 * et l'empreinte de l'archive entière — celle que l'organisme recalcule sur le fichier reçu.
 */
public record ContenuDuPaquet(String versionDuSchema, List<FichierDuPaquet> fichiers, Empreinte empreinte,
                              long octets) {

    public ContenuDuPaquet {
        if (versionDuSchema == null || versionDuSchema.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.donnees.paquet-nomme-version-schema-dont-extrait",
                    "Un paquet nomme la version du schéma dont il est extrait.");
        }
        if (fichiers == null || fichiers.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.donnees.paquet-contient-moins-manifeste",
                    "Un paquet contient au moins son manifeste.");
        }
        if (empreinte == null || octets <= 0) {
            throw new RegleMetierViolee("refus.domaine.donnees.paquet-porte-empreinte-taille-archive",
                    "Un paquet porte l'empreinte et la taille de son archive.");
        }
        fichiers = List.copyOf(fichiers);
    }

    /** Lignes de données de tous les fichiers, en-têtes exclus. */
    public long lignes() {
        return fichiers.stream().mapToLong(FichierDuPaquet::lignes).sum();
    }
}
