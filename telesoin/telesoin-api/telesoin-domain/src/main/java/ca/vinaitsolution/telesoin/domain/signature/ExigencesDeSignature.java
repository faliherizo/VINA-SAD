package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Ce qu'une règle exige d'un document (critère 4.8 du Devis, ADR-0041; addenda 1 Q18 et Q25, ADR-0173) : la
 * signature de l'auteur, puis un <em>circuit</em> de N étapes ordonnées, chacune confiée à un groupe (rôle ou
 * équipe) qui doit y apposer un nombre donné de signatures distinctes.
 *
 * <p>La règle d'avant la matrice — une cosignature par un rôle, puis une approbation par un rôle — est un circuit
 * de deux étapes au plus, d'une signature chacune : le constructeur {@link #ExigencesDeSignature(boolean, Optional,
 * Optional)} la décrit ainsi, et c'est sous cette forme que la migration 212 a repris les règles publiées.
 *
 * <p>Le rôle ou l'équipe, et non la profession, décide qui signe : la profession se déclare au profil par son
 * titulaire et n'est jamais une source d'autorisation; elle est consignée avec la signature, à titre de
 * renseignement.
 *
 * @param signatureRequise le document est attendu signé : il se montre « à signer » tant qu'il ne l'est pas
 * @param etapes           les étapes du circuit, rangées de 1 à N
 */
public record ExigencesDeSignature(boolean signatureRequise, List<EtapeDuCircuit> etapes) {

    /** Au plus autant d'étapes : un circuit plus long ne se termine pas dans un délai clinique. */
    public static final int AU_PLUS_D_ETAPES = 10;

    /** Aucune règle publiée : la signature reste possible, et rien d'autre n'est attendu. */
    public static final ExigencesDeSignature AUCUNE = new ExigencesDeSignature(false, List.of());

    public ExigencesDeSignature {
        etapes = List.copyOf(Objects.requireNonNullElse(etapes, List.<EtapeDuCircuit>of()));
        if (etapes.size() > AU_PLUS_D_ETAPES) {
            throw new RegleMetierViolee("refus.domaine.signature.circuit.trop-d-etapes",
                    "Un circuit compte au plus {{maximum}} étapes.", ParametreDeRefus.nombre("maximum", AU_PLUS_D_ETAPES));
        }
        for (int indice = 0; indice < etapes.size(); indice++) {
            if (etapes.get(indice).rang() != indice + 1) {
                throw new RegleMetierViolee("refus.domaine.signature.circuit.ordre-des-etapes",
                        "Les étapes du circuit se suivent sans trou, de 1 à N.");
            }
        }
        if (!signatureRequise && !etapes.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.signature.circuit.signature-d-abord",
                    "Une cosignature ou une approbation suit la signature de l'auteur : exigez d'abord la signature.");
        }
    }

    /** La règle d'avant la matrice : une cosignature puis une approbation, chacune par un rôle, si elle est exigée. */
    public ExigencesDeSignature(boolean signatureRequise, Optional<String> roleCosignataire,
                                Optional<String> roleApprobateur) {
        this(signatureRequise, classiques(roleCosignataire, roleApprobateur));
    }

    private static List<EtapeDuCircuit> classiques(Optional<String> cosignataire, Optional<String> approbateur) {
        List<EtapeDuCircuit> etapes = new ArrayList<>();
        code(cosignataire).ifPresent(role -> etapes.add(new EtapeDuCircuit(etapes.size() + 1, Etape.COSIGNATURE,
                GroupeDeSignataires.role(role), 1)));
        code(approbateur).ifPresent(role -> etapes.add(new EtapeDuCircuit(etapes.size() + 1, Etape.APPROBATION,
                GroupeDeSignataires.role(role), 1)));
        return etapes;
    }

    private static Optional<String> code(Optional<String> role) {
        return Objects.requireNonNullElse(role, Optional.<String>empty()).map(String::strip)
                .filter(texte -> !texte.isEmpty());
    }

    /** Vrai si le circuit compte au moins une étape de cette nature. */
    public boolean exige(Etape nature) {
        return etapes.stream().anyMatch(etape -> etape.nature() == nature);
    }

    /** Le rôle de la première étape de cette nature confiée à un rôle, s'il y en a une (lecture de l'ancienne règle). */
    public Optional<String> roleExigePour(Etape nature) {
        return etapes.stream()
                .filter(etape -> etape.nature() == nature && etape.groupe().nature() == GroupeDeSignataires.Nature.ROLE)
                .map(etape -> etape.groupe().code()).findFirst();
    }

    public Optional<String> roleCosignataire() {
        return roleExigePour(Etape.COSIGNATURE);
    }

    public Optional<String> roleApprobateur() {
        return roleExigePour(Etape.APPROBATION);
    }

    /** Les signatures attendues après celle de l'auteur, toutes étapes confondues. */
    public int signaturesAttendues() {
        return etapes.stream().mapToInt(EtapeDuCircuit::signaturesRequises).sum();
    }
}
