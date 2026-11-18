package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des profils d'utilisateur. */
@Repository
public class DepotProfilsJpa implements DepotProfils {

    private final Repositories.ProfilUtilisateurRepository profils;

    public DepotProfilsJpa(Repositories.ProfilUtilisateurRepository profils) {
        this.profils = profils;
    }

    @Override
    @Transactional
    public void enregistrer(ProfilUtilisateur profil) {
        ProfilUtilisateurJpa entite = profils.findById(profil.identifiantUtilisateur())
                .orElseGet(ProfilUtilisateurJpa::new);
        entite.setIdentifiantUtilisateur(profil.identifiantUtilisateur());
        entite.setEtablissement(profil.etablissement().code());
        entite.setNomAffichage(profil.nomAffichage());
        entite.setProfession(profil.profession().map(IdentifiantValeur::valeur).orElse(null));
        entite.setPrecisionProfession(profil.precisionProfession().orElse(null));
        entite.setModifieA(profil.modifieA().orElse(null));

        profil.photo().ifPresentOrElse(photo -> {
            entite.setPhoto(photo.contenu());
            entite.setPhotoType(photo.typeMime());
            entite.setPhotoDeposeeA(photo.deposeeA());
        }, () -> {
            entite.setPhoto(null);
            entite.setPhotoType(null);
            entite.setPhotoDeposeeA(null);
        });

        profils.save(entite);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProfilUtilisateur> parIdentifiant(String identifiantUtilisateur,
                                                      IdentifiantEtablissement etablissement) {
        return profils.findById(identifiantUtilisateur)
                // Le cloisonnement s'applique aussi au profil : la liste du personnel d'un
                // établissement voisin n'a pas à être lisible depuis celui-ci.
                .filter(entite -> entite.getEtablissement().equals(etablissement.code()))
                .map(DepotProfilsJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProfilUtilisateur> parIdentifiants(Collection<String> identifiants,
                                                   IdentifiantEtablissement etablissement) {
        if (identifiants == null || identifiants.isEmpty()) {
            return List.of();
        }
        return profils.findByIdentifiantUtilisateurInAndEtablissement(List.copyOf(identifiants),
                        etablissement.code()).stream()
                .map(DepotProfilsJpa::versDomaine)
                .toList();
    }

    private static ProfilUtilisateur versDomaine(ProfilUtilisateurJpa entite) {
        ProfilUtilisateur.Photo photo = entite.getPhoto() == null ? null
                : new ProfilUtilisateur.Photo(entite.getPhoto(), entite.getPhotoType(),
                        entite.getPhotoDeposeeA());

        return ProfilUtilisateur.reconstituer(entite.getIdentifiantUtilisateur(),
                new IdentifiantEtablissement(entite.getEtablissement()), entite.getNomAffichage(),
                entite.getProfession() == null ? null : new IdentifiantValeur(entite.getProfession()),
                entite.getPrecisionProfession(), photo, entite.getModifieA());
    }
}
