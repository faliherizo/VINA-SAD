package ca.vinaitsolution.telesoin.domain.education;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Fait de remise d'une fiche à un usager : qui, quoi, quand, et l'a-t-il ouverte.
 *
 * <p>Écriture seule, comme tous les faits du système (AD-03). La remise porte le
 * <strong>numéro de version</strong> de la fiche, pas seulement son code : republier une fiche ne
 * change donc pas ce qui a été remis avant.
 *
 * <p>L'accusé de lecture est une information de suivi, pas une preuve de compréhension. Il sert à
 * repérer les fiches que personne n'ouvre — ce qui en dit plus sur la fiche que sur les usagers.
 */
public record RemiseFiche(UUID identifiant, IdentifiantUsager usager,
                          IdentifiantEtablissement etablissement, String codeFiche,
                          int numeroVersion, String remisePar, Instant remiseA, Instant lueA) {

    public RemiseFiche {
        if (usager == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.education.remise-porte-toujours-usager-etablissement",
                    "Une remise porte toujours son usager et son établissement.");
        }
        if (codeFiche == null || codeFiche.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.education.fiche-remise-doit-etre-identifiee",
                    "La fiche remise doit être identifiée.");
        }
        if (numeroVersion < 1) {
            throw new RegleMetierViolee("refus.domaine.education.remise-porte-numero-version-effectivement-presente",
                    "La remise porte le numéro de version effectivement présenté.");
        }
        if (remisePar == null || remisePar.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.education.remise-toujours-imputable",
                    "Une remise est toujours imputable.");
        }
        if (remiseA == null) {
            throw new RegleMetierViolee("refus.domaine.education.horodatage-remise-obligatoire",
                    "L'horodatage de remise est obligatoire.");
        }
    }

    public static RemiseFiche remettre(IdentifiantUsager usager, FicheEducative fiche,
                                       String auteur, Instant maintenant) {
        return new RemiseFiche(UUID.randomUUID(), usager, fiche.etablissement(), fiche.code(),
                fiche.numeroVersion(), auteur, maintenant, null);
    }

    public RemiseFiche marquerLue(Instant maintenant) {
        return lueA != null ? this
                : new RemiseFiche(identifiant, usager, etablissement, codeFiche, numeroVersion,
                        remisePar, remiseA, maintenant);
    }

    public Optional<Instant> lecture() {
        return Optional.ofNullable(lueA);
    }
}
