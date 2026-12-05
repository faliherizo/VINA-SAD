package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Un jour férié du contrat (Devis 14.1, 14.8; ADR-0192), tenu par l'exploitation : il ne compte ni dans les heures de
 * soutien ni dans le préavis des travaux.
 *
 * <p>Seul l'avenir s'administre : un jour déjà passé a servi à compter des échéances de billets et des préavis, et les
 * recompter après coup changerait ce qui a été promis. Le jour même est passé, lui aussi : ses heures courent déjà.
 *
 * @param libelleEnAnglais facultatif — l'écran retombe sur le libellé français
 */
public record JourFerie(LocalDate jour, String libelle, String libelleEnAnglais, Inscription inscription) {

    /** Au plus, en caractères, pour chacun des deux libellés. */
    public static final int LIBELLE_AU_PLUS = 120;

    /** Qui a inscrit le jour, et quand. */
    public record Inscription(String par, Instant a) {

        public Inscription {
            if (par == null || par.isBlank() || a == null) {
                throw sansInscription();
            }
        }
    }

    public JourFerie {
        if (jour == null) {
            throw new RegleMetierViolee("refus.domaine.plateforme.jour-ferie-sans-date", "Un jour férié porte sa date.");
        }
        libelle = libelle == null ? "" : libelle.strip();
        libelleEnAnglais = libelleEnAnglais == null || libelleEnAnglais.isBlank() ? null : libelleEnAnglais.strip();
        if (libelle.isEmpty() || libelle.length() > LIBELLE_AU_PLUS
                || libelleEnAnglais != null && libelleEnAnglais.length() > LIBELLE_AU_PLUS) {
            throw new RegleMetierViolee("refus.domaine.plateforme.jour-ferie-libelle",
                    "Un jour férié porte un libellé français, et chaque libellé compte au plus {{maximum}} caractères.",
                    ParametreDeRefus.nombre("maximum", LIBELLE_AU_PLUS));
        }
        if (inscription == null) {
            throw sansInscription();
        }
    }

    private static RegleMetierViolee sansInscription() {
        return new RegleMetierViolee("refus.domaine.plateforme.jour-ferie-sans-inscription",
                "Un jour férié porte qui l'a inscrit, et quand.");
    }

    /** Inscrit un jour à venir : refusé s'il est passé, ou si c'est aujourd'hui. */
    public static JourFerie inscrire(LocalDate jour, String libelle, String libelleEnAnglais, Inscription inscription,
                                     LocalDate aujourdHui) {
        JourFerie inscrit = new JourFerie(jour, libelle, libelleEnAnglais, inscription);
        inscrit.exigerAVenir(aujourdHui);
        return inscrit;
    }

    /** Un jour férié ne se retire qu'avant d'être arrivé. */
    public void exigerAVenir(LocalDate aujourdHui) {
        if (!jour.isAfter(aujourdHui)) {
            throw new JourFeriePasse(jour);
        }
    }
}
