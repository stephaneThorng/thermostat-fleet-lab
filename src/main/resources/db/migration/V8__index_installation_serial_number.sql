ALTER TABLE installation WAIT 10
  ADD INDEX idx_installation_serial_number (serial_number),
  ALGORITHM=INPLACE,
  LOCK=NONE;
