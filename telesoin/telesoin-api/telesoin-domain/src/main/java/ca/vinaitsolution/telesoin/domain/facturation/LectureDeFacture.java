package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * La lecture d'une facture de prestataire selon une description de format (critère 9.1, ADR-0067 et ADR-0110). Chaque
 * ligne fautive est dite, avec son numéro dans le fichier et sans recopier ce qu'elle porte; aucune n'est devinée.
 */
public final class LectureDeFacture {

    public static final int LIGNES_MAXIMUM = 10_000;
    /** Au-delà, la lecture s'arrête : le format ne convient manifestement pas au fichier. */
    public static final int ERREURS_MAXIMUM = 100;

    private LectureDeFacture() {
    }

    /** Une ligne lue, et son numéro dans le fichier. */
    public record LigneLue(int numero, LigneDeFacture ligne) {
    }

    /** Les lignes lues, et les erreurs de celles qui ne se lisent pas. */
    public record Lecture(List<LigneLue> lues, List<String> erreurs) {

        public Lecture {
            lues = List.copyOf(lues);
            erreurs = List.copyOf(erreurs);
        }

        public List<LigneDeFacture> lignes() {
            return lues.stream().map(LigneLue::ligne).toList();
        }

        private static Lecture refusee(String erreur) {
            return new Lecture(List.of(), List.of(erreur));
        }
    }

    /** Une ligne du fichier, numérotée à partir de 1. */
    private record LigneBrute(int numero, String texte) {
    }

    public static Lecture lire(DescriptionDeFormat format, FichierDeFacture fichier) {
        if (fichier.estTropGros()) {
            return Lecture.refusee("Le fichier dépasse 2 Mio.");
        }
        EncodageDeFacture encodage = format.structure().encodage();
        Optional<String> texte = encodage.decoder(fichier.octets());
        if (texte.isEmpty()) {
            return Lecture.refusee("Le fichier n'est pas encodé en " + encodage.nom() + ".");
        }
        List<LigneBrute> utiles = utiles(texte.get(), format.structure().ignorees());
        if (utiles.size() > LIGNES_MAXIMUM + 1) {
            return Lecture.refusee("Une facture tient au plus 10 000 lignes.");
        }
        return lire(format, fichier, utiles);
    }

    private static Lecture lire(DescriptionDeFormat format, FichierDeFacture fichier, List<LigneBrute> utiles) {
        boolean entete = format.structure().entete();
        if (!entete) {
            return lireLesLignes(LectureDeLigne.sansEntete(format, fichier.prestataire()), utiles);
        }
        if (utiles.isEmpty()) {
            return Lecture.refusee("La ligne d'en-tête manque.");
        }
        try {
            return lireLesLignes(LectureDeLigne.avecEntete(format, fichier.prestataire(),
                    utiles.getFirst().texte()), utiles.subList(1, utiles.size()));
        } catch (RegleMetierViolee enteteIllisible) {
            return Lecture.refusee(enteteIllisible.getMessage());
        }
    }

    private static List<LigneBrute> utiles(String texte, StructureDuFichier.LignesIgnorees ignorees) {
        List<String> toutes = texte.lines().toList();
        List<LigneBrute> utiles = new ArrayList<>();
        for (int rang = ignorees.debut(); rang < toutes.size(); rang++) {
            if (!ignorees.ignore(toutes.get(rang))) {
                utiles.add(new LigneBrute(rang + 1, toutes.get(rang)));
            }
        }
        return utiles.subList(0, Math.max(0, utiles.size() - ignorees.fin()));
    }

    private static Lecture lireLesLignes(LectureDeLigne lecteur, List<LigneBrute> brutes) {
        if (brutes.size() > LIGNES_MAXIMUM) {
            return Lecture.refusee("Une facture tient au plus 10 000 lignes.");
        }
        List<LigneLue> lues = new ArrayList<>();
        List<String> erreurs = new ArrayList<>();
        for (LigneBrute brute : brutes) {
            try {
                lues.add(new LigneLue(brute.numero(), lecteur.lire(lues.size() + erreurs.size() + 1, brute.texte())));
            } catch (RegleMetierViolee fautive) {
                erreurs.add("Ligne " + brute.numero() + " : " + fautive.getMessage());
            }
            if (erreurs.size() == ERREURS_MAXIMUM) {
                erreurs.add("La lecture s'arrête après " + ERREURS_MAXIMUM + " lignes fautives.");
                break;
            }
        }
        if (brutes.isEmpty()) {
            erreurs.add("La facture ne porte aucune ligne.");
        }
        return new Lecture(lues, erreurs);
    }
}
