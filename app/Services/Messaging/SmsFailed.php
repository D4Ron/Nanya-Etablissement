<?php

namespace App\Services\Messaging;

/** The provider refused or could not be reached. $permanent: retrying will not help (bad number…). */
class SmsFailed extends \RuntimeException
{
    public function __construct(string $message, public readonly bool $permanent = false)
    {
        parent::__construct($message);
    }
}
