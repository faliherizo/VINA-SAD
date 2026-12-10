package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.time.LocalDate;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Un moteur que la plateforme offre pour un système d'IA (Devis 20.3, 21.2, 21.4) : qui il est, qui le
 * fournit, où il traite, et ce qu'il est.
 *
 * <p>La plateforme <em>offre</em> des moteurs; chaque établissement <em>retient</em> le sien
 * ({@link ChoixDesMoteursIa}). L'offre tient aux secrets d'accès, qui sont de l'exploitation; le choix
 * tient à l'autorisation écrite de l'organisme, qui est de l'établissement.
 *
 * @param cle                clé stable, en minuscules (« assistant-local »), que retient le choix d'un établissement
 * @param signature          désignation affichée sous chaque production (modèle et version, ou jeu de règles)
 * @param fournisseur        qui fournit le moteur : un tiers (21.4), ou la plateforme elle-même
 * @param lieu               où les données sont traitées (20.3)
 * @param fondeSurUnModele   modèle appris plutôt que règles déclarées : soumis à l'autorisation (ADR-0020)
 * @param transmetHorsDuParc des données quittent-elles l'infrastructure de l'établissement ?
 */
public record MoteurDIa(String cle, String signature, String fournisseur, LieuDeTraitement lieu,
                        boolean fondeSurUnModele, boolean transmetHorsDuParc) {

    private static final Pattern CLE = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");
    private static final int LONGUEUR_DE_CLE = 60;
    private static final int LONGUEUR_DE_TEXTE = 200;

    public MoteurDIa {
        if (cle == null || cle.length() > LONGUEUR_DE_CLE || !CLE.matcher(cle).matches()) {
            throw new MoteurIaInvalide("refus.domaine.plateforme.cle-de-moteur-ia-invalide",
                    "Un moteur d'IA porte une clé en minuscules, chiffres et traits d'union "
                    + "({{longueurDeCle}} caractères au plus) : « {{cle}} ».",
                    ParametreDeRefus.nombre("longueurDeCle", LONGUEUR_DE_CLE), ParametreDeRefus.texte("cle", cle));
        }
        signature = exiger(signature, "sa signature");
        fournisseur = exiger(fournisseur, "son fournisseur");
        if (lieu == null) {
            throw new MoteurIaInvalide("refus.domaine.plateforme.moteur-ia-declare-lieu-traitement-devis-20",
                    "Le moteur d'IA « {{cle}} » déclare son lieu de traitement (Devis 20.3).",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
    }

    private static String exiger(String texte, String quoi) {
        if (texte == null || texte.isBlank() || texte.strip().length() > LONGUEUR_DE_TEXTE) {
            throw new MoteurIaInvalide("refus.domaine.plateforme.moteur-ia-declare-caracteres",
                    "Un moteur d'IA déclare {{quoi}} ({{longueurDeTexte}} caractères au plus).",
                    ParametreDeRefus.texte("quoi", String.valueOf(quoi)),
                    ParametreDeRefus.nombre("longueurDeTexte", LONGUEUR_DE_TEXTE));
        }
        return texte.strip();
    }

    /** Un modèle appris est un usage d'IA : il exige l'autorisation écrite de l'organisme (Contrat 10.26). */
    public boolean estSoumisALAutorisation() {
        return fondeSurUnModele;
    }

    /** @throws MoteurHorsDuCanada si le moteur déclare traiter hors du Canada (Devis 20.3) */
    public void exigerAuCanada() {
        if (!lieu.estAuCanada()) {
            throw horsDuCanada();
        }
    }

    /**
     * Pourquoi ce moteur ne peut pas servir cet établissement ce jour-là; vide s'il le peut.
     *
     * <p>Deux verrous, dans cet ordre : le lieu (aucune autorisation ne vaut hors du Canada), puis, pour un
     * modèle, une autorisation en vigueur au registre — sans la règle de continuité, qui ne vaut que pour
     * un module activé avant le registre (ADR-0020).
     */
    public Optional<String> empechementLe(RegistreDesAutorisationsIa registre, LocalDate jour) {
        if (!lieu.estAuCanada()) {
            return Optional.of(horsDuCanada().getMessage());
        }
        if (!estSoumisALAutorisation()) {
            return Optional.empty();
        }
        return registre.empechementLe(jour);
    }

    /**
     * @param usage ce qui est refusé, dit à la personne qui le demande
     * @throws MoteurHorsDuCanada    si le moteur traite hors du Canada
     * @throws AutorisationIaRequise si un modèle n'est couvert par aucune autorisation en vigueur ce jour-là
     */
    public void exigerUtilisableLe(RegistreDesAutorisationsIa registre, LocalDate jour, String usage) {
        exigerAuCanada();
        if (estSoumisALAutorisation()) {
            registre.exigerPourLUsageLe(jour, usage);
        }
    }

    private MoteurHorsDuCanada horsDuCanada() {
        return new MoteurHorsDuCanada("refus.domaine.plateforme.moteur-hors-du-canada",
                "le moteur « {{signature}} » de {{fournisseur}} est déclaré traité hors du Canada ({{pays}}, "
                        + "{{region}}) : il n'est jamais sollicité (Devis 20.3)",
                ParametreDeRefus.texte("signature", signature), ParametreDeRefus.texte("fournisseur", fournisseur),
                ParametreDeRefus.texte("pays", lieu.pays()), ParametreDeRefus.texte("region", lieu.region()));
    }
}
