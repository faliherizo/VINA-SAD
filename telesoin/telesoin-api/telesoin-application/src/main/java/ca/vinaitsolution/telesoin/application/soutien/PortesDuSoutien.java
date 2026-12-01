package ca.vinaitsolution.telesoin.application.soutien;

import ca.vinaitsolution.telesoin.application.donnees.Horodatage;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.soutien.AccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.DepotAccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.RegistreDesActesDeSoutien;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.util.UUID;

/**
 * Ports de l'accès de soutien (Devis 16.7, ADR-0037), réunis : les cas d'utilisation de l'exploitation et
 * de l'établissement lisent les mêmes registres, et l'horodatage (horloge et identifiants) s'injecte ici.
 */
public record PortesDuSoutien(DepotAccesDeSoutien acces, RegistreDesActesDeSoutien actes,
                              DepotEtablissements etablissements, ParametresDEtablissement parametres,
                              Horodatage horodatage) {

    /** Plafond de durée, paramètre de l'établissement (module « plateforme »). */
    static final String PLAFOND = "soutienDureeMaximaleHeures";
    static final String MODULE = "plateforme";

    /** Un établissement inscrit, ou introuvable. */
    IdentifiantEtablissement etablissementInscrit(String code) {
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(code);
        if (etablissements.parIdentifiant(etablissement).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.soutien.aucun-etablissement-inscrit-sous-code",
                    "Aucun établissement inscrit sous le code « {{code}} ».",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        return etablissement;
    }

    /** L'accès de cet établissement, ou introuvable : un accès d'ailleurs n'existe pas, vu d'ici. */
    AccesDeSoutien accesDe(IdentifiantEtablissement etablissement, UUID identifiant) {
        return acces.acces(identifiant).filter(trouve -> trouve.etablissement().equals(etablissement))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.soutien.aucun-acces-soutien-etablissement",
                        "Aucun accès de soutien « {{identifiant}} » pour cet établissement.",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
    }

    int plafondEnHeures(IdentifiantEtablissement etablissement) {
        return Math.toIntExact(parametres.enVigueur(etablissement, MODULE).entier(PLAFOND));
    }

    VueAccesDeSoutien vue(AccesDeSoutien accesDeSoutien) {
        return VueAccesDeSoutien.de(accesDeSoutien, parametres.fuseau(accesDeSoutien.etablissement()),
                horodatage.maintenant());
    }
}
