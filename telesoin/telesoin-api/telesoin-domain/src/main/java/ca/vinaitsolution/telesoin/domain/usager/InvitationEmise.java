package ca.vinaitsolution.telesoin.domain.usager;

/**
 * Une invitation au portail tout juste émise, avec ses deux secrets en clair (US-642, ADR-0244). C'est le seul moment
 * où ils existent : rendus une fois à qui doit les remettre, ils ne sont conservés nulle part.
 */
public record InvitationEmise(InvitationAuPortailDeLUsager invitation, JetonDInvitation jeton, CodeDeRemise code) {
}
