package ca.vinaitsolution.telesoin.domain.profil;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Instant;
import java.util.Optional;

/**
 * Ce qu'une personne montre d'elle aux autres : son nom, son métier, sa photo.
 *
 * <p>Le profil n'est <strong>jamais</strong> une source d'autorisation. Il est modifiable par son
 * titulaire, et une donnée qu'on peut se donner à soi-même ne peut pas décider de ce à quoi on a
 * droit. Les habilitations continuent de venir du fournisseur d'identité, les consentements de la
 * base : le profil ne fait que rendre reconnaissable une personne déjà autorisée.
 *
 * <p>C'est pourtant utile, et pas cosmétique. Un usager âgé qui reçoit un appel de
 * « inf.tremblay » ne sait pas qui l'appelle ; un visage et « Infirmière Tremblay, infirmière » le
 * lui disent. C'est la différence entre décrocher et laisser sonner.
 *
 * <p>Le métier est une valeur du référentiel « profession » de l'établissement (ex-énumération
 * {@code Profession}, FONC-T03) : l'établissement ajoute « Ergothérapeute » sans livraison, et le
 * code ne décide que par attributs (ADR-0004), jamais par code de valeur.
 */
public final class ProfilUtilisateur {

    /** Taille maximale d'une photo, une fois ré-encodée. */
    public static final int OCTETS_MAXIMUM = 512 * 1024;

    /** Référentiel des métiers, déclaré par le module « identite ». */
    public static final String REFERENTIEL_DE_LA_PROFESSION = "profession";

    /**
     * Attribut : la valeur ne nomme aucun métier (« Autre »). Deux conséquences, lues ici : une
     * précision libre la <em>remplace</em> à l'affichage au lieu de s'y ajouter, et c'est elle que
     * montre un profil qui n'a encore rien déclaré.
     */
    public static final String ATTRIBUT_GENERIQUE = "estGenerique";

    /**
     * Attribut : le métier est soignant. Renseignement d'affichage seulement — l'accès est décidé
     * par les habilitations et les consentements, jamais par une profession que son titulaire se
     * donne lui-même.
     */
    public static final String ATTRIBUT_SOIGNANTE = "estSoignante";

    private final String identifiantUtilisateur;
    private final IdentifiantEtablissement etablissement;

    private String nomAffichage;
    /** Valeur du référentiel des métiers; absente tant que la personne n'a rien déclaré. */
    private IdentifiantValeur profession;
    private String precisionProfession;
    private Photo photo;
    private Instant modifieA;

    /**
     * Photo de profil, déjà validée et ré-encodée.
     *
     * <p>Les octets ne sont jamais ceux qu'a envoyés le navigateur : ils sont décodés puis
     * ré-encodés par l'infrastructure. Deux raisons, et la seconde compte davantage :
     *
     * <ul>
     *   <li>ce qui ne se décode pas comme une image n'en est pas une, quel que soit le type
     *       déclaré. Un type d'envoi est une déclaration du client, jamais une preuve ;</li>
     *   <li>le ré-encodage <strong>efface les métadonnées</strong>. Une photo prise au téléphone
     *       porte l'heure et, très souvent, les coordonnées GPS du lieu de la prise — c'est-à-dire
     *       le domicile de l'usager. Publier cela à son entourage soignant serait divulguer son
     *       adresse sans qu'il l'ait jamais décidé.
     *   </li>
     * </ul>
     */
    public record Photo(byte[] contenu, String typeMime, Instant deposeeA) {

        public Photo {
            if (contenu == null || contenu.length == 0) {
                throw new RegleMetierViolee("refus.domaine.profil.photo-profil-sans-contenu",
                        "Une photo de profil sans contenu n'en est pas une.");
            }
            if (contenu.length > OCTETS_MAXIMUM) {
                throw new RegleMetierViolee("refus.domaine.profil.photo-depasse-ko-apres-traitement",
                        "La photo dépasse {{octetsMaximum}} Ko après traitement.",
                        ParametreDeRefus.texte("octetsMaximum", String.valueOf(OCTETS_MAXIMUM / 1024)));
            }
            if (typeMime == null || typeMime.isBlank()) {
                throw new RegleMetierViolee("refus.domaine.profil.type-photo-obligatoire",
                        "Le type de la photo est obligatoire.");
            }
            if (deposeeA == null) {
                throw new RegleMetierViolee("refus.domaine.profil.date-depot-photo-obligatoire",
                        "La date de dépôt de la photo est obligatoire.");
            }
            contenu = contenu.clone();
        }

        @Override
        public byte[] contenu() {
            return contenu.clone();
        }
    }

    private ProfilUtilisateur(String identifiantUtilisateur, IdentifiantEtablissement etablissement) {
        if (identifiantUtilisateur == null || identifiantUtilisateur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.profil.profil-porte-toujours-identifiant-son-titulaire",
                    "Un profil porte toujours l'identifiant de son titulaire.");
        }
        if (etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.profil.profil-porte-toujours-son-etablissement",
                    "Un profil porte toujours son établissement.");
        }
        this.identifiantUtilisateur = identifiantUtilisateur.trim();
        this.etablissement = etablissement;
    }

    /**
     * Profil par défaut d'une personne qui n'en a pas encore renseigné.
     *
     * <p>Rendu plutôt qu'absent : un écran qui devrait traiter « pas de profil » différemment de
     * « profil vide » multiplie les cas sans rien apporter, et laisse apparaître des trous là où il
     * suffit d'afficher l'identifiant.
     */
    public static ProfilUtilisateur parDefaut(String identifiantUtilisateur,
                                              IdentifiantEtablissement etablissement) {
        ProfilUtilisateur profil = new ProfilUtilisateur(identifiantUtilisateur, etablissement);
        profil.nomAffichage = profil.identifiantUtilisateur;
        return profil;
    }

    /** Reconstitution depuis la persistance — réservée aux adaptateurs. */
    public static ProfilUtilisateur reconstituer(String identifiantUtilisateur,
                                                 IdentifiantEtablissement etablissement,
                                                 String nomAffichage, IdentifiantValeur profession,
                                                 String precisionProfession, Photo photo,
                                                 Instant modifieA) {
        ProfilUtilisateur profil = new ProfilUtilisateur(identifiantUtilisateur, etablissement);
        profil.nomAffichage = nomAffichage == null || nomAffichage.isBlank()
                ? profil.identifiantUtilisateur : nomAffichage;
        profil.profession = profession;
        profil.precisionProfession = precisionProfession;
        profil.photo = photo;
        profil.modifieA = modifieA;
        return profil;
    }

    /**
     * Met à jour ce que la personne montre d'elle.
     *
     * <p>Le nom affiché n'est pas libre au point de permettre l'usurpation : il est borné en
     * longueur et refuse les caractères de mise en forme, faute de quoi un nom pourrait imiter une
     * mention du système — « Équipe de soins » suivi d'espaces, par exemple, dans une liste où le
     * titre est affiché à côté.
     */
    public void decrire(String nouveauNom, IdentifiantValeur nouvelleProfession, String precision,
                        Instant maintenant) {
        if (nouveauNom == null || nouveauNom.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.profil.nom-affiche-obligatoire",
                    "Le nom affiché est obligatoire.");
        }
        String nom = nouveauNom.strip();
        if (nom.length() > 120) {
            throw new RegleMetierViolee("refus.domaine.profil.nom-affiche-tient-120-caracteres",
                    "Le nom affiché tient en 120 caractères.");
        }
        if (nom.chars().anyMatch(caractere -> Character.isISOControl(caractere))) {
            throw new RegleMetierViolee(
                    "refus.domaine.profil.nom-affiche-peut-contenir-caractere-mise-forme", "Le nom affiché ne peut pas contenir de caractère de mise en forme.");
        }
        if (nouvelleProfession == null) {
            throw new RegleMetierViolee("refus.domaine.profil.profession-obligatoire-valeur-generique-comme",
                    "La profession est obligatoire ; une valeur générique comme « Autre » convient.");
        }
        if (precision != null && precision.strip().length() > 120) {
            throw new RegleMetierViolee("refus.domaine.profil.precision-profession-tient-120-caracteres",
                    "La précision de profession tient en 120 caractères.");
        }

        this.nomAffichage = nom;
        this.profession = nouvelleProfession;
        this.precisionProfession = precision == null || precision.isBlank() ? null : precision.strip();
        this.modifieA = maintenant;
    }

    public void deposerLaPhoto(Photo nouvellePhoto, Instant maintenant) {
        if (nouvellePhoto == null) {
            throw new RegleMetierViolee("refus.domaine.profil.aucune-photo-deposer", "Aucune photo à déposer.");
        }
        this.photo = nouvellePhoto;
        this.modifieA = maintenant;
    }

    /**
     * Retire la photo.
     *
     * <p>Le retrait est immédiat et sans condition : une image de soi qu'on ne pourrait pas
     * reprendre serait une publication définitive, ce que personne n'accepte en connaissance de
     * cause.
     */
    public void retirerLaPhoto(Instant maintenant) {
        this.photo = null;
        this.modifieA = maintenant;
    }

    public String identifiantUtilisateur() {
        return identifiantUtilisateur;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public String nomAffichage() {
        return nomAffichage;
    }

    public Optional<IdentifiantValeur> profession() {
        return Optional.ofNullable(profession);
    }

    public Optional<String> precisionProfession() {
        return Optional.ofNullable(precisionProfession);
    }

    public Optional<Photo> photo() {
        return Optional.ofNullable(photo);
    }

    public Optional<Instant> modifieA() {
        return Optional.ofNullable(modifieA);
    }

    /**
     * Le métier montré aux autres : celui déclaré, sinon la valeur générique de l'établissement.
     *
     * <p>Une valeur déclarée puis désactivée reste montrée : c'est ce que la personne a dit d'elle.
     */
    public Optional<ValeurDeReferentiel> professionMontree(Referentiel professions) {
        return profession == null ? professionGenerique(professions)
                : Optional.of(professions.valeur(profession));
    }

    /**
     * Libellé complet du métier : la précision s'ajoute au libellé, et le remplace quand la valeur
     * ne nomme aucun métier — « Autre — Agente de planification » ne dit rien de plus que la
     * précision, et occupe deux fois la place dans une liste que l'usager parcourt du regard.
     */
    public Optional<String> libelleProfession(Referentiel professions) {
        Optional<ValeurDeReferentiel> montree = professionMontree(professions);
        if (precisionProfession == null) {
            return montree.map(valeur -> valeur.libelles().francais());
        }
        if (montree.isEmpty() || montree.get().attributVrai(ATTRIBUT_GENERIQUE)) {
            return Optional.of(precisionProfession);
        }
        return Optional.of("%s — %s".formatted(montree.get().libelles().francais(), precisionProfession));
    }

    /**
     * La valeur active, la première dans l'ordre de l'établissement, qui ne nomme aucun métier :
     * ce que montre une personne qui n'a encore rien déclaré. Aucune, si l'établissement n'en
     * désigne pas — on ne prête alors aucun métier plutôt que d'en inventer un.
     */
    public static Optional<ValeurDeReferentiel> professionGenerique(Referentiel professions) {
        return professions.valeurs().stream()
                .filter(ValeurDeReferentiel::active)
                .filter(valeur -> valeur.attributVrai(ATTRIBUT_GENERIQUE))
                .findFirst();
    }
}
