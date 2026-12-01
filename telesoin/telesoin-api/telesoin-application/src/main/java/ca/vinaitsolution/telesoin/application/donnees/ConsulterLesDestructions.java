package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.AttestationDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.InstructionDeDestruction;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.util.List;
import java.util.UUID;

/**
 * FONC-S06, FONC-S07 — l'administration de l'établissement voit les instructions de destruction
 * données pour son organisme, leur exécution, et télécharge l'attestation ou le compte rendu
 * (10.23.06 a : « rendre compte à celui-ci de la destruction »).
 *
 * <p>En lecture seule, et dans son seul établissement : l'identifiant d'une instruction ne traverse
 * pas les cloisons. Après une destruction de l'établissement entier, ses comptes n'existent plus;
 * l'attestation reste alors à l'exploitation, qui la transmet.
 */
public class ConsulterLesDestructions {

    private final DepotEtablissements etablissements;
    private final PortesDeLaDestruction portes;
    private final Horodatage horodatage;

    public ConsulterLesDestructions(DepotEtablissements etablissements, PortesDeLaDestruction portes,
                                    Horodatage horodatage) {
        this.etablissements = etablissements;
        this.portes = portes;
        this.horodatage = horodatage;
    }

    public List<VueInstructionDeDestruction> lister(ContexteAutorisation contexte) {
        contexte.exigerPermission("plateforme.destructions.consulter", Role.ROLE_TS_ADMINISTRATION);
        return portes.registre().de(contexte.etablissement()).stream()
                .map(instruction -> VueInstructionDeDestruction.de(instruction, portes.registre().journal(instruction),
                        horodatage.horlogeDe(contexte.etablissement()))).toList();
    }

    public AttestationDeDestruction attestation(ContexteAutorisation contexte, UUID identifiant) {
        contexte.exigerPermission("plateforme.destructions.consulter", Role.ROLE_TS_ADMINISTRATION);
        InstructionDeDestruction instruction = portes.registre().instruction(contexte.etablissement(), identifiant)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.donnees.aucune-instruction-destruction-votre-etablissement",
                        "Aucune instruction de destruction « {{identifiant}} » pour votre établissement.",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        Etablissement etablissement = etablissements.parIdentifiant(contexte.etablissement())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.donnees.etablissement-inconnu-registre",
                        "Établissement inconnu du registre."));
        return DetruireLesDonnees.attester(etablissement, instruction, portes);
    }
}
