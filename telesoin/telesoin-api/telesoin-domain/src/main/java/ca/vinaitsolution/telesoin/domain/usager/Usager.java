package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Personne suivie : qui elle est, et par quoi on la reconnaît.
 *
 * <p>Cette fiche manquait, et son absence se voyait partout. Un épisode de suivi s'ouvrait sur un
 * <em>identifiant technique</em> de trente-six caractères qu'il fallait connaître par avance ; la
 * recherche de cohorte ne pouvait porter que sur un code de protocole, faute de nom à chercher ;
 * inscrire quelqu'un supposait qu'il existe déjà, sans qu'aucun écran ne permette de le créer.
 *
 * <p>L'identité de rapprochement est le <strong>numéro d'assurance maladie</strong>, non le nom. Deux
 * personnes portent le même nom, une même personne en change, et l'orthographe varie d'un système à
 * l'autre — le NAM, lui, est unique, contrôlé par un chiffre de validation, et c'est celui que porte
 * le dossier clinique de l'Établissement.
 *
 * <p>L'identifiant technique demeure : il est ce que référencent les mesures, les alertes et les
 * consentements. Un NAM corrigé ne doit pas rompre ces liens, et un NAM ne doit jamais voyager vers
 * l'extraction — c'est le pseudonyme qui s'y substitue.
 */
public final class Usager {

    private final IdentifiantUsager identifiant;
    private final IdentifiantEtablissement etablissement;
    private final Instant creeA;
    private final String creePar;

    private NumeroAssuranceMaladie nam;
    private String nom;
    private String prenom;
    private LocalDate dateDeNaissance;
    private String telephone;
    private String courriel;
    private SourceUsager source;
    private Instant modifieA;

    private Usager(IdentifiantUsager identifiant, IdentifiantEtablissement etablissement,
                   Instant creeA, String creePar) {
        if (identifiant == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.usager.usager-porte-toujours-son-identifiant-son",
                    "Un usager porte toujours son identifiant et son établissement.");
        }
        if (creeA == null) {
            throw new RegleMetierViolee("refus.domaine.usager.date-creation-fiche-obligatoire",
                    "La date de création de la fiche est obligatoire.");
        }
        if (creePar == null || creePar.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.usager.creation-fiche-usager-toujours-imputable",
                    "La création d'une fiche d'usager est toujours imputable.");
        }
        this.identifiant = identifiant;
        this.etablissement = etablissement;
        this.creeA = creeA;
        this.creePar = creePar.trim();
    }

    /** Ce qui identifie une personne, indépendamment de sa provenance. */
    public record Identite(NumeroAssuranceMaladie nam, String nom, String prenom,
                           LocalDate dateDeNaissance, String telephone, String courriel) {
    }

    public static Usager inscrire(IdentifiantEtablissement etablissement, Identite identite,
                                  SourceUsager source, Instant maintenant, String auteur) {
        Usager usager = new Usager(new IdentifiantUsager(UUID.randomUUID()), etablissement,
                maintenant, auteur);
        usager.decrire(identite, source, maintenant);
        return usager;
    }

    /** Reconstitution depuis la persistance — réservée aux adaptateurs. */
    public static Usager reconstituer(IdentifiantUsager identifiant,
                                      IdentifiantEtablissement etablissement, Identite identite,
                                      SourceUsager source, Instant creeA, String creePar,
                                      Instant modifieA) {
        Usager usager = new Usager(identifiant, etablissement, creeA, creePar);
        usager.appliquer(identite);
        usager.source = source == null ? SourceUsager.SAISIE_MANUELLE : source;
        usager.modifieA = modifieA;
        return usager;
    }

    /**
     * Met à jour l'identité, en notant d'où vient la nouvelle version.
     *
     * <p>Le NAM peut changer : une saisie fautive se corrige. Ce qui ne change pas, c'est
     * l'identifiant technique — le corriger romprait le lien avec les mesures déjà reçues, et
     * l'historique clinique de la personne se scinderait en deux sans que rien ne le signale.
     */
    public void decrire(Identite identite, SourceUsager nouvelleSource, Instant maintenant) {
        appliquer(identite);
        this.source = nouvelleSource == null ? SourceUsager.SAISIE_MANUELLE : nouvelleSource;
        this.modifieA = maintenant;
    }

    private void appliquer(Identite identite) {
        if (identite == null || identite.nam() == null) {
            throw new RegleMetierViolee(
                    "refus.domaine.usager.numero-assurance-maladie-obligatoire-c-lui", "Le numéro d'assurance maladie est obligatoire : c'est lui qui permet de "
                            + "rapprocher la fiche du dossier clinique, et d'éviter les doublons.");
        }
        this.nam = identite.nam();
        this.nom = exiger(identite.nom(), () -> new RegleMetierViolee(
                "refus.domaine.usager.nom-de-famille-obligatoire", "Le nom de famille est obligatoire."));
        this.prenom = exiger(identite.prenom(), () -> new RegleMetierViolee(
                "refus.domaine.usager.prenom-obligatoire", "Le prénom est obligatoire."));

        if (identite.dateDeNaissance() == null) {
            throw new RegleMetierViolee("refus.domaine.usager.date-naissance-obligatoire",
                    "La date de naissance est obligatoire.");
        }
        this.dateDeNaissance = identite.dateDeNaissance();
        this.telephone = facultatif(identite.telephone());
        this.courriel = facultatif(identite.courriel());
    }

    private static String exiger(String valeur, Supplier<RegleMetierViolee> manquant) {
        if (valeur == null || valeur.isBlank()) {
            throw manquant.get();
        }
        String propre = valeur.strip();
        if (propre.length() > 120) {
            throw new RegleMetierViolee("refus.domaine.usager.champ-tient-120-caracteres",
                    "Ce champ tient en 120 caractères : « {{propre}} ».",
                    ParametreDeRefus.texte("propre", String.valueOf(propre)));
        }
        return propre;
    }

    private static String facultatif(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.strip();
    }

    /** Nom présenté à l'équipe : « Tremblay, Louise ». */
    public String nomAffichage() {
        return "%s, %s".formatted(nom, prenom);
    }

    public IdentifiantUsager identifiant() {
        return identifiant;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public NumeroAssuranceMaladie nam() {
        return nam;
    }

    public String nom() {
        return nom;
    }

    public String prenom() {
        return prenom;
    }

    public LocalDate dateDeNaissance() {
        return dateDeNaissance;
    }

    public Optional<String> telephone() {
        return Optional.ofNullable(telephone);
    }

    public Optional<String> courriel() {
        return Optional.ofNullable(courriel);
    }

    public SourceUsager source() {
        return source;
    }

    public Instant creeA() {
        return creeA;
    }

    public String creePar() {
        return creePar;
    }

    public Optional<Instant> modifieA() {
        return Optional.ofNullable(modifieA);
    }

    public Identite identite() {
        return new Identite(nam, nom, prenom, dateDeNaissance, telephone, courriel);
    }
}
