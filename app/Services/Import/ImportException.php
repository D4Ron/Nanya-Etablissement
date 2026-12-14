<?php

namespace App\Services\Import;

/** A file that cannot be imported at all (wrong format, empty, too long). */
class ImportException extends \RuntimeException {}
