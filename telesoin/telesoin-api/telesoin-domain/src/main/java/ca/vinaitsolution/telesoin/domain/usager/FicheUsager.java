package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * La fiche SAD d'un usager (critères 3.2 et 3.4 du Devis, ADR-0026) : son contenu et sa version.
 *
 * <p>La version sert deux fins. Elle refuse l'écrasement silencieux : deux personnes qui ouvrent la
 * même fiche et l'enregistrent l'une après l'autre ne doivent pas effacer sans le savoir ce que la
 * première a saisi. Et chaque révision produit la modification qui la décrit, champ par champ — c'est
 * elle que l'historique conserve.
 *
 * @param version nombre de révisions de la fiche; 0 pour une fiche jamais enregistrée
 */
public record FicheUsager(IdentifiantUsager usager, IdentifiantEtablissement etablissement, int version,
                          ContenuDeLaFiche contenu) {

    public FicheUsager {
        if (usager == null || etablissement == null || contenu == null) {
            throw new RegleMetierViolee("refus.domaine.usager.fiche-nomme-son-usager-son-etablissement-son",
                    "Une fiche nomme son usager, son établissement et son contenu.");
        }
        if (version < 0) {
            throw new RegleMetierViolee("refus.domaine.usager.version-fiche-jamais-negative",
                    "La version d'une fiche n'est jamais négative.");
        }
    }

    /** La fiche d'un usager à qui l'on n'a encore rien ajouté. */
    public static FicheUsager vierge(IdentifiantUsager usager, IdentifiantEtablissement etablissement) {
        return new FicheUsager(usager, etablissement, 0, ContenuDeLaFiche.vide());
    }

    /** La fiche révisée et la modification qui la décrit, à enregistrer ensemble. */
    public record Revision(FicheUsager fiche, ModificationDeLaFiche modification) {
    }

    /**
     * Révise la fiche, si le nouveau contenu change quelque chose.
     *
     * @param versionLue version que l'auteur avait sous les yeux en saisissant
     * @param libelle    libellé de chaque valeur de référentiel, pour l'historique en clair
     * @return la révision, ou rien si le contenu est identique
     * @throws RegleMetierViolee si la fiche a été révisée depuis que l'auteur l'a lue
     */
    public Optional<Revision> reviser(int versionLue, ContenuDeLaFiche nouveau,
                                      Function<IdentifiantValeur, String> libelle, String auteur, Instant maintenant) {
        if (versionLue != version) {
            throw new RegleMetierViolee("refus.domaine.usager.fiche-ete-modifiee-quelqu-autre-depuis-son",
                    "La fiche a été modifiée par quelqu'un d'autre depuis son ouverture : "
                    + "rechargez-la avant d'enregistrer, pour ne pas effacer ce qui a été saisi.");
        }
        List<ChangementDeChamp> changements = ChangementDeChamp.duContenu(contenu, nouveau, libelle);
        if (changements.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Revision(new FicheUsager(usager, etablissement, version + 1, nouveau),
                new ModificationDeLaFiche(usager, etablissement, auteur, maintenant, changements)));
    }
}
