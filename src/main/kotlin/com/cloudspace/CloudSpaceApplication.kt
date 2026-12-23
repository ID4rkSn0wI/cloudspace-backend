package com.cloudspace

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class CloudSpaceApplication

fun main(args: Array<String>) {
    runApplication<CloudSpaceApplication>(*args)
}
