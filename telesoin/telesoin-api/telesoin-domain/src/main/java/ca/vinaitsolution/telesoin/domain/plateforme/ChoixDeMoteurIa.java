package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.time.LocalDate;

/**
 * Le moteur qu'un établissement retient pour un système d'IA, à partir d'une date (Devis 20.3, 21.4).
 *
 * <p>Une ligne d'historique, jamais modifiée : revenir au moteur précédent est un nouveau choix. C'est ce
 * qui permet de répondre, après coup, à « quel moteur a rédigé cette lecture-là, et qui l'avait retenu ? ».
 *
 * @param systeme    clé du système (« assistant », « interpretation »…)
 * @param moteur     clé du moteur retenu ({@link MoteurDIa#cle()})
 * @param effectifDu premier jour, au calendrier de l'établissement, où le moteur sert
 * @param motif      pourquoi : une décision qui change le traitement des données se motive (ADR-0023)
 * @param saisie     qui l'a retenu, et quand
 */
public record ChoixDeMoteurIa(String systeme, String moteur, LocalDate effectifDu, String motif, TraceDeSaisie saisie) {

    public static final int LONGUEUR_DU_MOTIF = 500;
    private static final int LONGUEUR_DE_CLE = 60;

    public ChoixDeMoteurIa {
        if (estInvalide(systeme) || estInvalide(moteur)) {
            throw new MoteurIaInvalide("refus.domaine.plateforme.choix-moteur-ia-nomme-systeme-moteur",
                    "Un choix de moteur d'IA nomme son système et son moteur.");
        }
        if (effectifDu == null || saisie == null) {
            throw new MoteurIaInvalide("refus.domaine.plateforme.choix-moteur-ia-porte-date-effet-saisie",
                    "Un choix de moteur d'IA porte sa date d'effet et sa saisie.");
        }
        if (motif == null || motif.isBlank() || motif.strip().length() > LONGUEUR_DU_MOTIF) {
            throw new MoteurIaInvalide("refus.domaine.plateforme.choix-moteur-ia-motive-caracteres",
                    "Un choix de moteur d'IA se motive ({{longueurDuMotif}} caractères au plus).",
                    ParametreDeRefus.nombre("longueurDuMotif", LONGUEUR_DU_MOTIF));
        }
        motif = motif.strip();
    }

    private static boolean estInvalide(String cle) {
        return cle == null || cle.isBlank() || cle.length() > LONGUEUR_DE_CLE;
    }
}
