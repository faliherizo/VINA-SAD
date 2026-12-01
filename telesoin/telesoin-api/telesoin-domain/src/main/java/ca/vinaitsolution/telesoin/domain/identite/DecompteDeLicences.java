package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;

/**
 * Décompte des licences d'intervenants — dernier compteur exigé par la section 12 de l'avis.
 *
 * <p>Le compteur était porté absent au motif qu'il « dépend du modèle contractuel retenu ». C'est
 * confondre deux questions : le <em>prix</em> d'une licence dépend en effet du contrat, mais le
 * <em>nombre</em> d'accès professionnels ouverts, lui, est un fait déjà présent dans la base. Un
 * établissement qui demande combien de licences il consomme ne demande pas un tarif ; il demande
 * combien de personnes peuvent se connecter chez lui, et combien le font vraiment.
 *
 * <p>D'où trois chiffres plutôt qu'un, car un seul se lit toujours de travers :
 *
 * <ul>
 *   <li>les <strong>postes ouverts</strong> — ce que l'établissement paierait, quel que soit le
 *       modèle ;</li>
 *   <li>les <strong>postes occupés</strong> — ceux dont le titulaire s'est connecté récemment ;</li>
 *   <li>les <strong>postes suspendus</strong> — des comptes qui existent sans pouvoir servir. Ils
 *       sont comptés à part, et non parmi les ouverts : une désactivation qui continuerait d'être
 *       facturée passerait inaperçue, et c'est exactement le genre d'écart qu'une évaluation de
 *       quatorze mois est censée révéler.</li>
 * </ul>
 *
 * <p>L'occupation se mesure à la <strong>dernière connexion</strong>, non à l'activité clinique.
 * Compter les auteurs d'actes cliniques aurait été plus flatteur et faux : la gestionnaire de parc
 * et l'administratrice des comptes occupent une licence sans jamais poser d'acte clinique, et les
 * omettre aurait sous-évalué la consommation réelle de l'établissement.
 */
public record DecompteDeLicences(long postesOuverts, long postesOccupes, long postesSuspendus,
                                 long joursDeReference) {

    public DecompteDeLicences {
        if (postesOuverts < 0 || postesOccupes < 0 || postesSuspendus < 0) {
            throw new RegleMetierViolee("refus.domaine.identite.decompte-licences-peut-etre-negatif",
                    "Un décompte de licences ne peut pas être négatif.");
        }
        if (postesOccupes > postesOuverts) {
            throw new RegleMetierViolee("refus.domaine.identite.poste-occupe-necessairement-poste-ouvert-occupes-ouverts",
                    "Un poste occupé est nécessairement un poste ouvert : {{postesOccupes}} occupés pour {{postesOuverts}} ouverts.",
                    ParametreDeRefus.texte("postesOccupes", String.valueOf(postesOccupes)),
                    ParametreDeRefus.texte("postesOuverts", String.valueOf(postesOuverts)));
        }
        if (joursDeReference <= 0) {
            throw new RegleMetierViolee("refus.domaine.identite.periode-reference-doit-couvrir-moins-jour",
                    "La période de référence doit couvrir au moins un jour.");
        }
    }

    /**
     * Établit le décompte à partir du registre des comptes de l'établissement.
     *
     * <p>Le registre est la seule source possible : les habilitations viennent de lui, et un compte
     * qui n'y figure pas ne peut se connecter nulle part.
     */
    public static DecompteDeLicences etablir(Collection<CompteUtilisateur> comptes,
                                             Instant maintenant, Duration reference) {
        if (comptes == null || maintenant == null || reference == null) {
            throw new RegleMetierViolee("refus.domaine.identite.registre-instant-periode-tous-requis",
                    "Le registre, l'instant et la période sont tous requis.");
        }
        if (reference.compareTo(Duration.ofDays(1)) < 0) {
            // Le décompte est rendu en jours : une période plus courte s'arrondirait à zéro et
            // rendrait la définition qui accompagne le chiffre littéralement fausse.
            throw new RegleMetierViolee("refus.domaine.identite.periode-reference-doit-couvrir-moins-journee",
                    "La période de référence doit couvrir au moins une journée.");
        }

        Instant seuil = maintenant.minus(reference);
        long ouverts = 0;
        long occupes = 0;
        long suspendus = 0;

        for (CompteUtilisateur compte : comptes) {
            if (!occupeUneLicence(compte)) {
                continue;
            }
            if (!compte.estActif()) {
                suspendus++;
                continue;
            }
            ouverts++;
            if (compte.derniereConnexion().filter(quand -> !quand.isBefore(seuil)).isPresent()) {
                occupes++;
            }
        }

        return new DecompteDeLicences(ouverts, occupes, suspendus, reference.toDays());
    }

    private static boolean occupeUneLicence(CompteUtilisateur compte) {
        return compte.roles().stream().anyMatch(Role::consommeUneLicenceDIntervenant);
    }

    /**
     * Postes payés que personne n'utilise. C'est le seul des quatre chiffres qui appelle une
     * décision : le lire, c'est savoir combien de licences pourraient être rendues.
     */
    public long postesInutilises() {
        return postesOuverts - postesOccupes;
    }

    /** Un indicateur sans sa règle ne s'interprète pas — la règle voyage donc avec le chiffre. */
    public String definitionRetenue() {
        return "Un poste est ouvert lorsqu'un compte actif de l'établissement porte au moins un rôle "
                + "professionnel ; il est occupé lorsque son titulaire s'est connecté au cours des "
                + "%d derniers jours. Les usagers et leurs proches n'occupent pas de licence."
                        .formatted(joursDeReference);
    }
}
