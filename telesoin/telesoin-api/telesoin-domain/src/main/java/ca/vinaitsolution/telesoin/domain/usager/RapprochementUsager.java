package ca.vinaitsolution.telesoin.domain.usager;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Comparaison, champ par champ, entre l'identité du dossier clinique et la fiche locale.
 *
 * <p>Garde-fou avant tout rapatriement. Écraser une fiche locale par celle du dossier clinique
 * paraît sans risque — c'est la source de référence — mais l'équipe a pu corriger un numéro de
 * téléphone que le dossier n'a pas encore, et l'écrasement le perdrait sans trace. L'écart est donc
 * <strong>montré</strong>, et la décision revient à la personne qui inscrit.
 *
 * <p>Trois issues, et une seule demande un arbitrage :
 *
 * <ul>
 *   <li>{@code NOUVEAU} — aucune fiche locale pour ce numéro : rapatriement direct ;</li>
 *   <li>{@code IDENTIQUE} — la fiche existe et concorde : rien à faire, et le dire évite de
 *       recréer un doublon « pour être sûr » ;</li>
 *   <li>{@code DIVERGENT} — au moins un champ diffère : l'écart est présenté champ par champ.</li>
 * </ul>
 */
public record RapprochementUsager(String nam, Issue issue, List<Ecart> ecarts) {

    public enum Issue {
        NOUVEAU("Aucune fiche locale : la personne sera créée"),
        IDENTIQUE("La fiche locale concorde avec le dossier clinique"),
        DIVERGENT("La fiche locale diffère du dossier clinique");

        private final String libelle;

        Issue(String libelle) {
            this.libelle = libelle;
        }

        public String libelle() {
            return libelle;
        }
    }

    /** Écart sur un champ : ce que dit le dossier clinique, ce que dit la fiche locale. */
    public record Ecart(String champ, String libelle, String dossierClinique, String local,
                        boolean differe) {
    }

    public RapprochementUsager {
        ecarts = ecarts == null ? List.of() : List.copyOf(ecarts);
    }

    /**
     * Compare une identité venue du dossier clinique à la fiche locale, s'il y en a une.
     *
     * <p>Fonction pure : elle ne lit ni base ni horloge, et se teste donc exhaustivement.
     */
    public static RapprochementUsager comparer(Usager.Identite source, Optional<Usager> local) {
        Usager.Identite cible = local.map(Usager::identite).orElse(null);

        List<Ecart> ecarts = new ArrayList<>();
        ecarts.add(ecart("nom", "Nom de famille", source.nom(), cible == null ? null : cible.nom()));
        ecarts.add(ecart("prenom", "Prénom", source.prenom(), cible == null ? null : cible.prenom()));
        ecarts.add(ecart("dateDeNaissance", "Date de naissance", texte(source.dateDeNaissance()),
                cible == null ? null : texte(cible.dateDeNaissance())));
        ecarts.add(ecart("telephone", "Téléphone", source.telephone(),
                cible == null ? null : cible.telephone()));
        ecarts.add(ecart("courriel", "Courriel", source.courriel(),
                cible == null ? null : cible.courriel()));

        Issue issue;
        if (cible == null) {
            issue = Issue.NOUVEAU;
        } else if (ecarts.stream().noneMatch(Ecart::differe)) {
            issue = Issue.IDENTIQUE;
        } else {
            issue = Issue.DIVERGENT;
        }
        return new RapprochementUsager(source.nam().valeur(), issue, ecarts);
    }

    private static Ecart ecart(String champ, String libelle, String source, String local) {
        return new Ecart(champ, libelle, source, local,
                !Objects.equals(normaliser(source), normaliser(local)));
    }

    /**
     * Normalise avant de comparer.
     *
     * <p>Sans cela, « Tremblay » et « tremblay  » compteraient pour un écart, et l'équipe
     * arbitrerait des différences qui n'en sont pas — jusqu'à cesser de lire l'écran.
     */
    private static String normaliser(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.strip().toLowerCase();
    }

    private static String texte(java.time.LocalDate date) {
        return date == null ? null : date.toString();
    }

    public boolean demandeUnArbitrage() {
        return issue == Issue.DIVERGENT;
    }
}
