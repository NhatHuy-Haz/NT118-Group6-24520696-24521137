-- Provision each authorized vet/pet pair through a trusted database administrator.
CREATE TABLE IF NOT EXISTS vet_pet_access (
    vet_user_id uuid REFERENCES users(id) ON DELETE CASCADE,
    pet_id uuid REFERENCES pets(id) ON DELETE CASCADE,
    PRIMARY KEY (vet_user_id, pet_id)
);
