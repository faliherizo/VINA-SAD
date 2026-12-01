package ca.vinaitsolution.telesoin.application.exercice;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Catalogue d'une nature dont les références sont les valeurs d'un référentiel — types de note, types de
 * plan (ADR-0039, ADR-0056). Le référentiel est nommé par sa clé : le module qui le déclare n'est pas
 * requis par celui des comptes, et le catalogue des référentiels le résout.
 *
 * <p>Une valeur désactivée reste désignable : on règle encore un type qu'on retire, et ses notes ou ses
 * plans passés se relisent.
 */
public final class TypesDUnReferentiel implements CatalogueDeConsignation {

    private final NatureDeConsignation nature;
    private final String referentiel;
    private final ConsulterLesReferentiels referentiels;

    public TypesDUnReferentiel(NatureDeConsignation nature, String referentiel, ConsulterLesReferentiels referentiels) {
        this.nature = nature;
        this.referentiel = referentiel;
        this.referentiels = referentiels;
    }

    @Override
    public NatureDeConsignation nature() {
        return nature;
    }

    @Override
    public List<ReferenceConsignable> references(IdentifiantEtablissement etablissement) {
        return referentiels.referentiel(etablissement, referentiel).valeurs().stream()
                .map(valeur -> new ReferenceConsignable(nature, valeur.id().valeur().toString(),
                        valeur.libelles().francais(), valeur.active()))
                .toList();
    }

    @Override
    public String exigerConnue(IdentifiantEtablissement etablissement, String saisie) {
        IdentifiantValeur identifiant = new IdentifiantValeur(uuid(saisie));
        return referentiels.referentiel(etablissement, referentiel).valeurs().stream()
                .map(ValeurDeReferentiel::id)
                .filter(identifiant::equals)
                .findFirst()
                .map(id -> id.valeur().toString())
                .orElseThrow(() -> new RegleMetierViolee("refus.application.exercice.valeur-existe-referentiel-etablissement-choisissez-liste",
                        "Cette valeur n'existe pas au référentiel « {{referentiel}} » de l'établissement : choisissez-la dans la liste.",
                        ParametreDeRefus.texte("referentiel", String.valueOf(referentiel))));
    }

    private static UUID uuid(String saisie) {
        try {
            return UUID.fromString(Optional.ofNullable(saisie).orElse("").strip());
        } catch (IllegalArgumentException invalide) {
            throw new RegleMetierViolee("refus.application.exercice.type-designe-identifiant-valeur-referentiel",
                    "Un type se désigne par l'identifiant de sa valeur de référentiel.");
        }
    }
}
