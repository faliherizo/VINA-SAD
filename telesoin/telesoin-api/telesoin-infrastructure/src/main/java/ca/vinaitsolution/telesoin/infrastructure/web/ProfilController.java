package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.profil.GererMonProfil;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.profil.Profession;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.infrastructure.profil.NormalisateurDePhoto;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Profils : nom affiché, métier, photo.
 *
 * <p>L'écriture est strictement réflexive — chacun ne modifie que le sien, sans exception
 * administrative. Un profil modifiable par un tiers permettrait de faire dire à quelqu'un qu'il est
 * médecin dans la liste où l'usager choisit qui appeler.
 *
 * <p>La lecture est ouverte aux personnes du même établissement : un nom et un métier ne sont pas
 * des données cliniques, et les cacher rendrait la liste des correspondants inutilisable.
 */
@RestController
@RequestMapping("/api/profils")
public class ProfilController {

    private final GererMonProfil gererMonProfil;
    private final NormalisateurDePhoto normalisateur;
    private final FournisseurContexte fournisseurContexte;

    public ProfilController(GererMonProfil gererMonProfil, NormalisateurDePhoto normalisateur,
                            FournisseurContexte fournisseurContexte) {
        this.gererMonProfil = gererMonProfil;
        this.normalisateur = normalisateur;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeDescription(@NotBlank String nomAffichage, @NotNull Profession profession,
                                     String precision) {
    }

    public record VueProfession(String code, String libelle) {
    }

    @GetMapping("/professions")
    public List<VueProfession> professions() {
        return Arrays.stream(Profession.values())
                .map(profession -> new VueProfession(profession.name(), profession.libelle()))
                .toList();
    }

    @GetMapping("/moi")
    public GererMonProfil.VueProfil monProfil(HttpServletRequest requete) {
        return gererMonProfil.monProfil(contexte(requete));
    }

    @PutMapping("/moi")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decrire(HttpServletRequest requete, @RequestBody DemandeDescription demande) {
        gererMonProfil.decrire(contexte(requete), new GererMonProfil.Description(
                demande.nomAffichage(), demande.profession(), demande.precision()));
    }

    /**
     * Dépose une photo.
     *
     * <p>Le fichier n'est jamais conservé tel quel : il est décodé, recadré, réduit et ré-encodé.
     * C'est ce qui efface les métadonnées de prise de vue — coordonnées GPS du domicile comprises —
     * et ce qui établit qu'il s'agissait bien d'une image.
     */
    @PostMapping("/moi/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deposerLaPhoto(HttpServletRequest requete, @RequestParam("fichier") MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) {
            throw new RegleMetierViolee("Aucun fichier reçu.");
        }
        byte[] recu;
        try {
            recu = fichier.getBytes();
        } catch (IOException illisible) {
            throw new RegleMetierViolee("Le fichier n'a pas pu être lu. Réessayez.");
        }

        NormalisateurDePhoto.PhotoNormalisee photo = normalisateur.normaliser(recu);
        gererMonProfil.deposerLaPhoto(contexte(requete), photo.contenu(), photo.typeMime());
    }

    @DeleteMapping("/moi/photo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirerLaPhoto(HttpServletRequest requete) {
        gererMonProfil.retirerLaPhoto(contexte(requete));
    }

    @GetMapping("/{identifiant}")
    public GererMonProfil.VueProfil profil(HttpServletRequest requete,
                                           @PathVariable String identifiant) {
        return gererMonProfil.profilDe(contexte(requete), identifiant);
    }

    /**
     * Photo d'une personne.
     *
     * <p>Mise en cache par le navigateur, mais en cache <strong>privé</strong> : une photo de
     * profil est une donnée personnelle, et un relais partagé n'a pas à en conserver de copie. La
     * durée est courte, de sorte qu'un retrait de photo produise un effet visible sans qu'il faille
     * vider le cache.
     */
    @GetMapping("/{identifiant}/photo")
    public ResponseEntity<byte[]> photo(HttpServletRequest requete, @PathVariable String identifiant) {
        return gererMonProfil.photoDe(contexte(requete), identifiant)
                .map(ProfilController::versReponse)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private static ResponseEntity<byte[]> versReponse(ProfilUtilisateur.Photo photo) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.typeMime()))
                .cacheControl(CacheControl.maxAge(java.time.Duration.ofMinutes(5)).cachePrivate())
                .body(photo.contenu());
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
