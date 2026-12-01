package ca.vinaitsolution.telesoin.application.profil;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce qu'une personne montre d'elle, et qu'elle seule peut changer.
 *
 * <p>Une seule règle d'autorisation, et elle tient en une phrase : <strong>chacun modifie son
 * propre profil, personne ne modifie celui d'un autre</strong>. Il n'y a pas d'exception
 * administrative. Un profil modifiable par un tiers permettrait de faire dire à quelqu'un qu'il est
 * médecin — dans une liste où l'usager choisit qui appeler, c'est une usurpation d'identité
 * professionnelle, et elle passerait inaperçue.
 *
 * <p>La lecture, elle, est ouverte aux personnes du même établissement : un nom et un métier ne
 * sont pas des données cliniques, et les cacher rendrait la liste des correspondants inutilisable.
 * La photo suit la même règle — c'est déjà elle qui est publiée dans cette liste.
 */
public class GererMonProfil {

    private final DepotProfils depot;
    private final ConsulterLesReferentiels referentiels;
    private final Clock horloge;

    public GererMonProfil(DepotProfils depot, ConsulterLesReferentiels referentiels, Clock horloge) {
        this.depot = depot;
        this.referentiels = referentiels;
        this.horloge = horloge;
    }

    /**
     * @param profession identifiant de la valeur du référentiel des métiers montrée — la valeur
     *                   générique tant que rien n'est déclaré —, ou {@code null} s'il n'y en a aucune
     */
    public record VueProfil(String identifiant, String nomAffichage, String profession,
                            String libelleProfession, String precisionProfession,
                            boolean avecPhoto, Instant modifieA) {
    }

    /** @param profession identifiant d'une valeur active du référentiel des métiers (FONC-T03) */
    public record Description(String nomAffichage, UUID profession, String precision) {
    }

    /** Mon profil, ou celui par défaut si je n'en ai pas encore renseigné. */
    public VueProfil monProfil(ContexteAutorisation contexte) {
        return versVue(charger(contexte, contexte.identifiantUtilisateur()), professions(contexte));
    }

    public VueProfil profilDe(ContexteAutorisation contexte, String identifiantUtilisateur) {
        return versVue(charger(contexte, identifiantUtilisateur), professions(contexte));
    }

    @Journalise(ActeJournalise.MODIFIER_SON_PROFIL)
    public void decrire(ContexteAutorisation contexte, Description description) {
        ProfilUtilisateur profil = charger(contexte, contexte.identifiantUtilisateur());
        // Un métier désactivé reste lisible sur les profils qui le portent, mais ne se choisit plus.
        ValeurDeReferentiel profession = referentiels.exigerActive(contexte.etablissement(),
                ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION, description.profession());
        profil.decrire(description.nomAffichage(), profession.id(), description.precision(),
                horloge.instant());
        depot.enregistrer(profil);
    }

    /**
     * Dépose une photo déjà normalisée par l'infrastructure.
     *
     * <p>Le cas d'utilisation reçoit des octets d'image et un type, jamais un fichier envoyé tel
     * quel : le décodage, la vérification et le ré-encodage — qui effacent les métadonnées de prise
     * de vue, coordonnées GPS comprises — relèvent de l'adaptateur, qui seul dispose d'une
     * bibliothèque d'images. Le domaine, lui, n'a pas à connaître les formats.
     */
    @Journalise(ActeJournalise.MODIFIER_SON_PROFIL)
    public void deposerLaPhoto(ContexteAutorisation contexte, byte[] contenu, String typeMime) {
        ProfilUtilisateur profil = charger(contexte, contexte.identifiantUtilisateur());
        profil.deposerLaPhoto(
                new ProfilUtilisateur.Photo(contenu, typeMime, horloge.instant()), horloge.instant());
        depot.enregistrer(profil);
    }

    @Journalise(ActeJournalise.MODIFIER_SON_PROFIL)
    public void retirerLaPhoto(ContexteAutorisation contexte) {
        ProfilUtilisateur profil = charger(contexte, contexte.identifiantUtilisateur());
        profil.retirerLaPhoto(horloge.instant());
        depot.enregistrer(profil);
    }

    /** Photo d'une personne du même établissement, pour l'afficher dans une liste. */
    public Optional<ProfilUtilisateur.Photo> photoDe(ContexteAutorisation contexte,
                                                     String identifiantUtilisateur) {
        return depot.parIdentifiant(identifiantUtilisateur, contexte.etablissement())
                .flatMap(ProfilUtilisateur::photo);
    }

    /**
     * Charge un profil, en refusant tout franchissement d'établissement.
     *
     * <p>Le cloisonnement s'applique ici comme partout : un profil n'est pas une donnée clinique,
     * mais la liste du personnel d'un établissement voisin n'a pas à être lisible pour autant.
     */
    private ProfilUtilisateur charger(ContexteAutorisation contexte, String identifiantUtilisateur) {
        if (identifiantUtilisateur == null || identifiantUtilisateur.isBlank()) {
            throw new RessourceIntrouvable("refus.application.profil.aucun-utilisateur-designe",
                    "Aucun utilisateur désigné.");
        }
        if (contexte.identifiantUtilisateur() == null) {
            throw new AccesRefuse("refus.application.profil.aucune-identite-profil-titulaire",
                    "Aucune identité : le profil n'a pas de titulaire.");
        }
        return depot.parIdentifiant(identifiantUtilisateur, contexte.etablissement())
                .orElseGet(() -> ProfilUtilisateur.parDefaut(identifiantUtilisateur,
                        contexte.etablissement()));
    }

    private Referentiel professions(ContexteAutorisation contexte) {
        return referentiels.referentiel(contexte.etablissement(), ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION);
    }

    private static VueProfil versVue(ProfilUtilisateur profil, Referentiel professions) {
        return new VueProfil(profil.identifiantUtilisateur(), profil.nomAffichage(),
                profil.professionMontree(professions).map(valeur -> valeur.id().valeur().toString()).orElse(null),
                profil.libelleProfession(professions).orElse(null),
                profil.precisionProfession().orElse(null), profil.photo().isPresent(),
                profil.modifieA().orElse(null));
    }
}
